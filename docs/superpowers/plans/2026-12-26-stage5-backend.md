# Stage 5 Backend (Firebase import, links, polish) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Do three things:
- Bring the old app's Firebase Realtime Database data into PostgreSQL with a best-effort importer that is safe to run twice.
- Let the app turn any old or new share link (or old QR code) into a numeric id.
- Fix the checkout lookup parked in stage 4.

**Architecture:**
- A new `importer` package runs only under the `import` profile. It is an `ApplicationRunner` that reads the export with Jackson's tree model and writes with `JdbcTemplate` upserts keyed on `legacy_id` or on natural keys. It prints a report, then exits.
- A new `link` package serves `GET /api/v1/links/{kind}/{key}`.
- One migration, `V5`, adds the missing `legacy_id` columns.

**Tech Stack:** unchanged from stage 4 (Spring Boot 4.2.1, Java 17, JPA, `JdbcTemplate`, Flyway, embedded PostgreSQL, Jackson 3 `tools.jackson.*`, jsoup 1.24.1). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md`, sections 6, 7.3 (share links), 7.7 (importer) and 9 (stage 5).
- Earlier follow-ups: `docs/superpowers/stage{1,2,3,4}-followups.md`. Stage 3 asks for `updated_at = created_at` on imported posts and a lookup for old post links. Stage 4 parks the batched variant check as stage 5's first fix.
- The app plan `docs/superpowers/plans/2026-12-26-stage5-compose-app.md` consumes `GET links/{kind}/{key}`.

## Old data layout (read from the old app's code, 2026-12-26)

The export is one JSON object, with these top-level nodes. Every field may be missing, and every reader defaults it.

- **List strings:** lists are stored as one string from `ArrayList.toString()`, e.g. `"[a, b, c]"`, and `"[]"` when empty. Parse them with `ListString.parse(s)`: remove one leading `[` and one trailing `]`, split on `", "`, trim each item, and drop blank items.
- **Timestamps** are epoch millis as JSON numbers, except where noted. Some are negative (noted), so always use `Math.abs`.

| Node | Shape → target |
|---|---|
| `User/{uid}` | `name, email, phone, address, image, date, status, token, password` → `users` (`legacy_id = uid`). **`password` and `token` are never read.** `status` is ignored (all `OFFLINE`). |
| `parents/{key}` | `name, image, order` (a **string** like `"3"`; anything that isn't an int becomes 0) → `parent_categories.sort_order` |
| `children/{key}` | `name, image, PushIdParents` (exactly this casing) → `child_categories` |
| `Trademark/{key}` | `name, image` → `trademarks` |
| `Advertisement/{key}` | `text, image` → `advertisements` (`created_by` null) |
| `product/{key}` | `productName, price, lastPrice, description` (HTML), `date, adminId` (seller uid), `childCategoryId, tradeMark` (a trademark **name**), `type` (`"new"`/`"used"`, missing → `"new"`), `images` (list string), `colors` (list string of signed ARGB ints, e.g. `"[-65536]"`), `colorsName` (parallel list string), `sizes` and `keywords` (list strings). **Legacy variant:** `Image` (one URL) instead of `images`; `keywords` as plain text; no `type`/`sizes`/`colors`. |
| `Rate/{productKey}/{uid}` | a bare **string** like `"4.5"` → `product_ratings.stars` = round half up, clamped to 1–5 |
| `commentsProduct/{productKey}/{commentKey}` | `comment, date, userId` → `product_comments` |
| `Favorite/{uid}/{productKey}` | `{id}` → `favorites` |
| `recentSearch/{uid}` | `{recentSearch: "q1,q2,q3"}` (comma-separated, no brackets) → `recent_searches`, keeping the **last 20**, with `searched_at` increasing in list order |
| `Cart/{uid}/{key}` | `productId, quantity, toggleItemColor` (a colour **name**), `toggleItemSize` → `cart_items` |
| `Orders/{sellerUid}/{key}` | `productId, quantity, buyerId, name, phone, anotherPhone, address, date, toggleItemColor, toggleItemSize, locationUri` → `orders` `PENDING` + one `order_items` row |
| `RecentOrder/{key}` | the same fields minus `name`; `sellerId` is a field → `orders` `ACCEPTED`, `decided_at = created_at = date` |
| `chats/{a}/{b}/{msgKey}` | **mirrored**: every message appears under both users. Fields: `sender, receiver, message, type, date`. Dedupe by `msgKey`. |
| `chatList/{uid}/{other}` | ignored: conversations come from messages |
| `Stories/{uid}/{key}` | **skipped**: all expired (24 h). The report counts them under the reason "story expired". |
| `Groups/{groupKey}` | `name, details, time, createdBy, image, cover` → `groups` |
| `Groups/{groupKey}/Posts/{postKey}` | `adminId, time` (**negative**), `text, type` (`"image"`/`"video"`), `meme` → `posts` + `post_media`. `meme` is a list string for `image` and one raw URL for `video`. |
| `Likes/{postKey}/{uid}` | a string: `Like→LIKE, Love→LOVE, Smile→HAHA, Wow→WOW, Sad→SAD, Angry→ANGRY`; anything else is skipped → `post_reactions` |
| `commentsGroup/{groupKey}/{postKey}/{commentKey}` | `comment, time, userId` → `post_comments` |
| `ReplyOnComments/{groupKey}/{commentKey}/{replyKey}` | `replyComment, time, userId` → `post_comments` with `parent_comment_id` = the comment's row, on the parent's post |
| `LikesOnComments/{commentKey}/{uid}` | `true` → `comment_likes` |

**Chat message mapping** (`type` → new type, body, media):
- `text` → `TEXT`, with `message` as the body. A `message` ending in `"  @$@this@message@deleted"` gets `deleted_at = created_at`, and the body is the text before the marker.
- `image`/`video`/`voice`/`file` → `IMAGE`/`VIDEO`/`VOICE`/`FILE`, with `media_url = message` and a null body.
- `location`: `"[30.05,31.23]"` → `LOCATION`, with the body `"30.05,31.23"`. A value that doesn't parse is skipped.
- `contact`: `"Name\nPhone"` → `CONTACT`, with the body `{"name":"Name","phone":"Phone"}` (written with Jackson). A value without a newline is skipped.
- Old `reply` (quoted text only) is dropped.

## Global Constraints

- **Stage 1–4 rules still bind:**
  - the response envelope, with every success HTTP 200;
  - errors 401/403/404/409/422;
  - camelCase DTO records;
  - Java 17, no Lombok;
  - no N+1 on any list;
  - readable messages.
- **Schema:** never edit V1–V4. This plan adds `V5__legacy_keys.sql` only, with exactly these changes:
  - `ALTER TABLE product_comments ADD COLUMN legacy_id VARCHAR(128) UNIQUE;`
  - `ALTER TABLE post_comments ADD COLUMN legacy_id VARCHAR(128) UNIQUE;`
- **Importer command (spec 7.7):** `java -jar backend.jar --spring.profiles.active=dev,import --import.file=<path>`. Under `import`:
  - `spring.main.web-application-type=none` (in `application-import.yml`);
  - the three dev seeders (`DevDataSeeder`, `DevGroupSeeder`, `DevSalesSeeder`) do not run: their profile becomes `"dev & !import"`;
  - the runner exits the JVM with code 0 when the import finishes and 1 when the file can't be read or parsed.
- **Importer behaviour:**
  - **Idempotent:**
    - Rows with a `legacy_id` use `INSERT … ON CONFLICT (legacy_id) DO UPDATE`.
    - Natural-key rows use `ON CONFLICT DO NOTHING` (or `DO UPDATE` for `stars` and `quantity`): `product_ratings`, `favorites`, `cart_items`, `post_reactions`, `comment_likes`.
    - A product's images, colours and sizes, and a post's media, are deleted and re-inserted for that row.
    - `recent_searches` for an imported user are replaced.
    - Two runs on the same file leave identical row counts.
  - **The order `legacy_id`** is the Firebase key (`Orders` keys and `RecentOrder` keys never collide: `buyer:product:millis` vs `seller:product:millis`).
  - **Conversations** are upserted on `(user_a_id, user_b_id)`, with `last_message_at` = the newest imported message. `conversation_reads` for both users point at the newest message, so imported chats are not unread.
  - **Never crashes on one bad record.** Each record is mapped inside a try/catch, and a failure becomes a skip with a reason. A record whose user, product, category, group, post or comment is missing (in the file or the database) is skipped with the reason `"<what> <key> not found"`.
  - **Passwords:** imported users get `password_hash = NULL` and set one through "Forgot password". The old `password` field is never read, logged or stored. Device tokens are not imported.
  - **Users:**
    - Email is trimmed and lower-cased. A missing or blank email is a skip.
    - An email already used by a different row (one with another or no `legacy_id`) is a skip with the reason "email already used".
    - Emails in `app.admin-emails` get `role = ADMIN`.
  - **Products:**
    - `price` and `last_price` are scaled to 2 places. A missing `lastPrice`, or one below `price`, becomes `price`. A negative price or one above 9 999 999 999.99 is a skip.
    - `discount` uses `SellerProductService.discount(price, lastPrice)`.
    - `description_html` is cleaned with the stage 4 `HtmlCleaner`.
    - `keywords` is the parsed list joined with single spaces.
    - `condition` is `USED` for `"used"`, otherwise `NEW`.
    - The trademark is matched by name, case-insensitively. No match gives `trademark_id = NULL`.
    - Colours: hex is `String.format("#%06X", argb & 0xFFFFFF)`. The name is `colorsName[i]` when present, otherwise the hex. Each colour name is cut to 64 characters.
    - After ratings are imported, `avg_rating` and `rating_count` are recomputed for imported products in one statement.
  - **Times:**
    - `created_at` comes from the old millis.
    - Posts get `updated_at = created_at`.
    - Missing times use `now()`.
  - **Orders:**
    - `unit_price` is the product's imported price, and `total = unit_price × quantity` (old orders had no price).
    - `recipient_name` is `name`, or for `RecentOrder` the buyer's name.
    - A missing `phone` or `address` becomes `''`.
    - Latitude and longitude are the first two decimal numbers found in `locationUri`, if both are in range. Otherwise they are null.
    - The order's seller must be the product's seller. If not, the record is a skip.
- **Report:** `ImportReport` holds:
  - `imported`: a map from table name to the number of rows written, in insertion order;
  - `skipped`: a list of `Skip(path, reason)`, where `path` is like `product/-Nabc`.

  The runner logs a summary (counts per table, and skip counts grouped by reason) and writes every skip, one per line, to `import-report.txt` in the working directory.
- **Links:** `GET /api/v1/links/{kind}/{key}` needs a signed-in user.
  - `kind` is `product|group|post|user`, case-insensitive. Any other kind is 422 on `kind`: "Unknown link type.".
  - A numeric key is looked up by `id`; anything else by `legacy_id`.
  - A deleted product, or a missing row, is 404: "This link doesn't point to anything in MarktInHome.".
  - Success returns `data: {"kind":"product","id":12}`, with `kind` lower-case.
- **Process:** never run two Gradle builds at once, and never run `./gradlew --stop`. A backend may already be running on port 8080 from a standalone jar; never stop it or the postgres on 54329. Tests use their own embedded postgres. The importer is never run against the dev database by an implementer: only tests run it.

## Review Focus

1. **Running the import twice** changes no counts and duplicates nothing, including the mirrored chat messages and re-inserted images. Test: Task 4 `secondRunChangesNothing`.
2. **A malformed or dangling record** is a reported skip, and the rest of the file still imports. Malformed means a product with no seller node, a rating `"abc"`, a `colors` string that isn't a list, a post whose group is gone, or a `Likes` value `"Laugh"`. Tests: Task 3 `badRecordsAreSkippedWithReasons`, Task 4 `danglingSocialRecordsAreSkipped`.
3. **The old plain-text password never reaches the database or the log.** Test: Task 3 `passwordsAreNeverImported` (asserts `password_hash IS NULL` and that the captured log output doesn't contain the fixture password).
4. **Old share links resolve.** An old product key, an old group key `uid:millis` (it contains a colon), an old post key `push:millis` and an old user uid each return the new numeric id. A deleted product is 404. Test: Task 2 `legacyKeysResolve`, `deletedProductLinkIs404`.
5. **The batched variant check** finds a stale colour or size exactly as before, with a fixed number of queries whatever the number of cart lines. Test: Task 1 `variantCheckQueryCountIsConstant`.

---

## File structure

```
backend/src/main/resources/db/migration/V5__legacy_keys.sql
backend/src/main/resources/application-import.yml
backend/src/main/java/com/doubleclick/marktinhome/
├── order/OrderService.java                         (modify: batched requireVariantsStillOffered)
├── catalog/ProductColorRepository, ProductSizeRepository (modify: findByProductIdIn)
├── link/LinkController, LinkService, dto/LinkDto
├── dev/DevDataSeeder, DevGroupSeeder, DevSalesSeeder (modify: @Profile("dev & !import"))
└── importer/
    ├── ImportRunner.java          (@Profile("import") ApplicationRunner, exit codes, report file)
    ├── FirebaseImporter.java      (run(Path) → ImportReport; calls the steps in order)
    ├── ImportReport.java          (imported counts, skips)
    ├── LegacyValues.java          (ListString.parse, colorHex, millis→OffsetDateTime, text/number readers)
    ├── CatalogImport.java         (users, parents, children, trademarks, ads, products, ratings, comments, favorites, searches, cart)
    └── SocialImport.java          (orders, chats, groups, posts, reactions, comments, replies, comment likes, stories-skip)
backend/src/test/resources/import/firebase-export.json   (fixture covering every node + bad records)
backend/src/test/java/com/doubleclick/marktinhome/{order/CheckoutVariantQueryTest, link/LinkControllerTest, importer/*Test}.java
```

---

### Task 1: Batched colour/size check at checkout

**Files:**
- Modify: `order/OrderService.java` (`requireVariantsStillOffered`), `catalog/ProductColorRepository.java`, `catalog/ProductSizeRepository.java`
- Test: `backend/src/test/java/com/doubleclick/marktinhome/order/CheckoutVariantQueryTest.java`

**Interfaces:**
- Produces: `List<ProductColor> findByProductIdIn(Collection<Long> productIds)` and `List<ProductSize> findByProductIdIn(Collection<Long> productIds)`.

- [ ] **Step 1: Write the failing test** `variantCheckQueryCountIsConstant`.
  - Register a test `StatementInspector` (through `hibernate.session_factory.statement_inspector` in `@TestPropertySource`) that counts SQL statements reading `product_colors` or `product_sizes`.
  - Check out a cart with 1 variant line, then a cart with 4 variant lines across 4 products. Assert that the count during each `checkout` is ≤ 2.
  - Keep the existing stale-variant tests green. They already pin the 422 on `cart` text "<name> is no longer available in that colour or size. Remove it from your cart and add it again.".
- [ ] **Step 2: Run it.** Run `./gradlew test --tests '*CheckoutVariantQueryTest*'`. Expected: FAIL (4 lines → 4+ selects).
- [ ] **Step 3: Implement.** Collect the product ids of lines with a colour or size, load colours and sizes once each with `findByProductIdIn`, group them by product id, and check each line against the maps. Skip a query when no line needs it. Keep the error text and the first-stale-line order unchanged.
- [ ] **Step 4: Run all tests.** Run `./gradlew test`. Expected: all pass (245 + new).
- [ ] **Step 5: Commit.** `backend: batch the checkout colour/size check`

### Task 2: V5 migration and link resolution

**Files:**
- Create: `V5__legacy_keys.sql`, `link/LinkController.java`, `link/LinkService.java`, `link/dto/LinkDto.java`
- Modify: `user/UserRepository.java` (`findByLegacyId`), `group/PostRepository.java` (`findByLegacyId`), and `ProductEntity`/`Comment` entities only if a mapping is needed for the new columns (not required for JPA if unmapped)
- Test: `link/LinkControllerTest.java`

**Interfaces:**
- Produces:
  - `record LinkDto(String kind, long id)`;
  - `GET /api/v1/links/{kind}/{key}`, as in Global Constraints.
- The new `legacy_id` columns on `product_comments`/`post_comments` are used by Task 3/4 through SQL only.

- [ ] **Step 1: Write the failing tests:**
  - `legacyKeysResolve`: seed rows with `legacy_id`s `-NprodKey123`, `uidA:1650000000000` (group), `-Npost:1650000000001` (post) and `uidA` (user). Each `GET links/{kind}/{key}` returns the right numeric id, and `kind` is lower-case even for `PRODUCT`.
  - `numericKeysResolve`: numeric keys return the same id for all four kinds.
  - `deletedProductLinkIs404`: soft-deleted product → 404 with the exact message.
  - `unknownKindIs422`: `GET links/order/1` → 422 on `kind`.
  - `missingIs404`: `GET links/group/nope` → 404.
  - `linksNeedSignIn`: no token → 401.
- [ ] **Step 2: Run them.** Run `./gradlew test --tests '*LinkControllerTest*'`. Expected: FAIL.
- [ ] **Step 3: Implement** the migration and `LinkService.resolve(String kind, String key)`. Reuse the existing "numeric → id, else legacy_id" helpers in `ProductService`/`GroupService` where they are public, and add `findByLegacyId` to users and posts. The path variable may contain `:`; make sure Spring doesn't treat it as a suffix or matrix parameter (add a test key with a colon, as above).
- [ ] **Step 4: Run all tests.** Run `./gradlew test`. Expected: all pass; Flyway applies V5.
- [ ] **Step 5: Commit.** `backend: V5 legacy keys and link resolution`

### Task 3: Importer, part 1 (command, report, users and catalog)

**Files:**
- Create: `application-import.yml`, `importer/{ImportRunner, FirebaseImporter, ImportReport, LegacyValues, CatalogImport}.java`, and the fixture `src/test/resources/import/firebase-export.json` (the catalog part: 3 users incl. one admin email and one sharing an email with an existing row, 2 parents, 3 children, 2 trademarks, 1 ad, 4 products incl. one legacy `Image`/`TotalRating` variant, ratings, comments, favorites, a recent-search string of 25 terms, cart lines, and the bad records from Review Focus 2)
- Modify: the three `dev/*Seeder.java` profiles
- Test: `importer/LegacyValuesTest.java`, `importer/CatalogImportTest.java`

**Interfaces:**
- Produces:
  - `ImportReport FirebaseImporter.run(Path file)`, which Task 4 extends by adding `SocialImport` after `CatalogImport`;
  - `ImportReport.count(String table, int n)`;
  - `ImportReport.skip(String path, String reason)`;
  - `LegacyValues.parseList(String)`;
  - `LegacyValues.colorHex(long argb)`;
  - `LegacyValues.time(JsonNode millis)` returning `OffsetDateTime` or null, using `Math.abs`;
  - `LegacyValues.text(JsonNode, String field)` returning a trimmed string or null;
  - `LegacyValues.number(JsonNode, String field)` returning a `BigDecimal` or null; it accepts numbers and numeric strings.
  - Lookup maps the steps share, held in `FirebaseImporter` during one run: legacy key → new id for users, children, products, groups, posts and post comments. Each is filled from the database first (`SELECT id, legacy_id … WHERE legacy_id IS NOT NULL`), so re-runs and partial files resolve.

- [ ] **Step 1: Write the failing tests:**
  - `LegacyValuesTest`:
    - `"[a, b, c]"` → `[a, b, c]`; `"[]"` → `[]`; `"[https://x/a.png?b=1, https://x/c.png]"` keeps both URLs; `null` → `[]`;
    - `colorHex(-65536)` = `"#FF0000"`, `colorHex(-16711936)` = `"#00FF00"`;
    - `time(-1650000000000)` = `time(1650000000000)`.
  - `CatalogImportTest`:
    - `importsCatalog`: the counts per table match the fixture. The legacy-variant product has one image and condition `NEW`. Colours carry hex and names. The description has no `<html>`, `<script>` or attributes. The trademark is matched case-insensitively. A recent-search string of 25 terms keeps the last 20. The cart colour is a colour name.
    - `ratingsUpdateProductAverages`: `"4.5"` → 5 stars and `"2.4"` → 2. The product shows `avg_rating` 3.50 and `rating_count` 2.
    - `adminEmailBecomesAdmin`.
    - `passwordsAreNeverImported`.
    - `badRecordsAreSkippedWithReasons`: each bad record from Review Focus 2 that belongs to the catalog part appears in `skipped` with a non-blank reason, and the good rows are still there. The `"email already used"` user is skipped.
    - `exitCodes`: call the runner's `int importFile(Path)` helper, not `System.exit`. A missing file → 1. Malformed JSON → 1. The fixture → 0, and `import-report.txt` is written to a temp working directory passed in.
- [ ] **Step 2: Run them.** Run `./gradlew test --tests '*importer*'`. Expected: FAIL.
- [ ] **Step 3: Implement** in the order users → parents → children → trademarks → ads → products (with images, colours, sizes) → ratings (+ recompute) → product comments (`legacy_id` = comment key) → favorites → recent searches → cart.
  - Each step reads its node with `JsonNode.properties()` and maps one record per try/catch.
  - Run everything in one transaction per step (`TransactionTemplate`), so a crash mid-file leaves earlier steps committed and a re-run completes them.
- [ ] **Step 4: Run all tests.** Run `./gradlew test`. Expected: all pass. The dev seeders still run under `dev`: a test with only `test` is unaffected.
- [ ] **Step 5: Commit.** `backend: Firebase importer, users and catalog`

### Task 4: Importer, part 2 (orders, chat and groups)

**Files:**
- Create: `importer/SocialImport.java`
- Modify: `importer/FirebaseImporter.java` (call `SocialImport` after `CatalogImport`), and the fixture (the social part: a pending `Orders` entry with `locationUri` `"geo:30.0444,31.2357"`, a `RecentOrder`, an order whose product seller differs from the node's seller, mirrored chats with every message type, a deleted-marker message, a bad location, a contact, 2 stories, 2 groups (keys with `:`), image and video posts, reactions including `"Smile"` and `"Laugh"`, comments, a reply, comment likes, and a post whose group is missing)
- Test: `importer/SocialImportTest.java`, `importer/ImportIdempotencyTest.java`

**Interfaces:**
- Consumes: Task 3's `FirebaseImporter`, `ImportReport`, `LegacyValues` and the lookup maps.

- [ ] **Step 1: Write the failing tests:**
  - `SocialImportTest`:
    - `importsOrders`: the pending order is `PENDING` with lat/lng 30.0444/31.2357, and the total is price × quantity. The `RecentOrder` is `ACCEPTED`, with `decided_at` and the buyer's name as recipient. The seller-mismatch order is skipped.
    - `importsChatsOnce`: mirrored messages are stored once. Every type maps as in the table, with the contact body as JSON and the location body `"30.05,31.23"`. The deleted-marker message has `deleted_at` and its body has no marker. The conversation `last_message_at` is the newest message, and both users' reads point to it.
    - `storiesAreReportedNotImported`: 2 skips with the reason "story expired", and the `stories` table is unchanged.
    - `importsGroups`: groups and posts are present. The post time is positive and `updated_at = created_at`. The image post has 2 media in order, and the video post has 1 `VIDEO`. `"Smile"` → `HAHA`. The reply has the right parent and the same post. Comment likes are imported.
    - `danglingSocialRecordsAreSkipped`: the orphan post, the `"Laugh"` reaction and the bad location are skipped with reasons.
  - `ImportIdempotencyTest.secondRunChangesNothing`: run the full fixture twice, then compare `SELECT count(*)` for every table in V1 and V5. They must be equal, and the second report's skip list must equal the first's.
- [ ] **Step 2: Run them.** Run `./gradlew test --tests '*importer*'`. Expected: FAIL.
- [ ] **Step 3: Implement** in the order orders → chats (collect from both mirror sides, dedupe by key, sort by time, upsert conversations, then messages, then reads) → stories (skip) → groups → posts and media → reactions → group comments → replies → comment likes.
- [ ] **Step 4: Run all tests.** Run `./gradlew test`. Expected: all pass.
- [ ] **Step 5: Add a "How to import" section** to `backend/README.md`. If there is no README, create a short one. The section covers:
  - Exporting from Firebase: console → Realtime Database → ⋮ → Export JSON.
  - Stopping the running backend first, because both use the embedded postgres in `backend/data/pg`.
  - The command from Global Constraints.
  - Where the report goes.
  - That imported users sign in after "Forgot password".
- [ ] **Step 6: Commit.** `backend: Firebase importer, orders, chat and groups`
