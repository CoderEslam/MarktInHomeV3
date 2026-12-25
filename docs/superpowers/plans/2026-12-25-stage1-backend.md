# Stage 1 Backend (foundation + shopping) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Spring Boot backend in `backend/` with the full PostgreSQL schema and working APIs for accounts, uploads, catalog browsing, favorites, ratings, product comments, cart, checkout and seller order handling.

**Architecture:** One Spring Boot app, packages by feature (`controller`/`service`/`repository`/`entity`/`dto` inside each). Every response uses the `{status, data, message[, meta]}` envelope the developer's Kotlin apps already parse. Auth is an opaque bearer token per device stored hashed in `access_tokens`. Dev and tests run on an embedded PostgreSQL (zonky), so nothing needs to be installed.

**Tech Stack:** Java 17, Gradle 8.14.3 (Kotlin DSL), Spring Boot 4.2.1 (`spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation`, `-flyway`), `org.flywaydb:flyway-database-postgresql`, PostgreSQL JDBC, `io.zonky.test:embedded-postgres:2.2.3` + `io.zonky.test.postgres:embedded-postgres-binaries-bom:18.7.0`, `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.3.1`, JUnit 5 + `spring-boot-starter-webmvc-test` + `spring-boot-starter-security-test`.

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md` (sections 6, 7). The app plan `docs/superpowers/plans/2026-12-25-stage1-compose-app.md` consumes the API contract defined here.

## Global Constraints

- Base path `/api/v1`. Every success is **HTTP 200** with `{"status":"success","data":<payload>,"message":""}`. Creates return the created object; deletes return `data: null`.
- Errors use the same envelope with `"status":"error"`, a user-readable `message`, and codes 401 / 403 / 404 / 409 / **422**. A 422 carries `data: {"errors": {"field": ["message", ...]}}`.
- Paged lists: `data: [rows]` plus top-level `"meta": {"current_page", "per_page", "total", "last_page"}`. Query params are `page` (1-based, default 1) and `perPage` (default 20, max 50).
- JSON DTO fields are camelCase (Java records). Only `meta` keys are snake_case. Timestamps are ISO-8601 UTC strings; money is a JSON number with 2 decimals.
- Package root: `com.doubleclick.marktinhome`. Java 17. No Lombok.
- No secrets in the repo: `app.admin-emails`, SMTP and storage settings come from `application-*.yml` with env-var overrides.
- Passwords are BCrypt. Plain-text passwords are never stored or logged.
- `backend/` is its own Gradle build. Never touch the old `app/` module or the root build.

## Review Focus

1. **Expired or revoked token:** any authenticated call answers 401 **in the JSON envelope** (never an HTML page or an empty body), so the app's `SessionExpiry` can react. A wrong password on `auth/login` is also 401 with a message. Test: Task 3 `revokedTokenGets401Envelope`.
2. **Adding the same product, color and size to the cart twice** merges into one line with the quantities summed, never a duplicate row or a 500 from the unique constraint. Test: Task 7 `addingSameLineTwiceMergesQuantity`.
3. **Price changes between cart and checkout:** the order stores the price at the moment of checkout, and later product edits don't change past orders. Test: Task 8 `orderKeepsPriceAtCheckout`.
4. **A seller accepting an order twice, or someone else's order:** a second accept or cancel gives 409, and a non-seller gets 404 (they don't learn the order exists). Tests: Task 8 `acceptingTwiceIs409`, `otherUserCannotSeeOrDecideOrder`.
5. **Old share links:** `GET /products/{id}` works with the old Firebase key string as well as the new numeric id. Test: Task 5 `productByLegacyId`.

---

## File structure

```
backend/
├── settings.gradle.kts, build.gradle.kts, gradlew, gradlew.bat, gradle/wrapper/*
├── src/main/resources/
│   ├── application.yml, application-dev.yml, application-test.yml
│   └── db/migration/V1__schema.sql
├── src/main/java/com/doubleclick/marktinhome/
│   ├── MarktInHomeApplication.java
│   ├── common/        ApiResponse, PageMeta, ApiException, GlobalExceptionHandler, EmbeddedPostgresConfig, Paging
│   ├── security/      SecurityConfig, TokenAuthFilter, CurrentUser, TokenService
│   ├── auth/          AuthController, AuthService, dto/*, PasswordResetCode(+Repository)
│   ├── user/          User, UserRepository, UserController (me), UserDto, Role
│   ├── upload/        UploadController, StorageService, LocalStorageService, Upload(+Repository), WebConfig (/files/**)
│   ├── catalog/       entities (ParentCategory, ChildCategory, Trademark, Product, ProductImage, ProductColor, ProductSize,
│   │                  ProductRating, ProductComment, Favorite, RecentSearch, Advertisement), repositories,
│   │                  CatalogController, ProductController, HomeController, FavoriteController, services, dto/*
│   ├── cart/          CartItem, CartItemRepository, CartService, CartController, dto/*
│   ├── order/         Order, OrderItem, OrderStatus, repositories, OrderService, OrderController, dto/*
│   └── dev/           DevDataSeeder
└── src/test/java/com/doubleclick/marktinhome/
    ├── support/ApiTestBase.java
    └── one *IT.java per task
```

---

### Task 1: Gradle project, envelope, error handling, embedded PostgreSQL

**Files:**
- Create: `backend/settings.gradle.kts`, `backend/build.gradle.kts`, `backend/gradlew`, `backend/gradlew.bat`, `backend/gradle/wrapper/gradle-wrapper.jar` (copy from repo root), `backend/gradle/wrapper/gradle-wrapper.properties` (`gradle-8.14.3-bin.zip`), `backend/.gitignore` (`build/`, `.gradle/`, `storage/`, `data/`)
- Create: `MarktInHomeApplication.java`, `common/ApiResponse.java`, `common/PageMeta.java`, `common/ApiException.java`, `common/GlobalExceptionHandler.java`, `common/EmbeddedPostgresConfig.java`, `common/Paging.java`
- Create: `application.yml`, `application-dev.yml`, `application-test.yml`, `db/migration/V1__schema.sql` (empty placeholder in this task: `SELECT 1;`)
- Test: `src/test/java/.../support/ApiTestBase.java`, `common/EnvelopeIT.java` (with a test-only controller in the test sources)

**Interfaces:**
- Produces:
  - `record ApiResponse<T>(String status, T data, String message, PageMeta meta)` with `static <T> ApiResponse<T> ok(T data)`, `static <T> ApiResponse<List<T>> page(org.springframework.data.domain.Page<T> page)`, `static ApiResponse<Object> error(String message, Object data)`. `meta` is omitted from JSON when null (`@JsonInclude(NON_NULL)` on the field).
  - `record PageMeta(@JsonProperty("current_page") int currentPage, @JsonProperty("per_page") int perPage, long total, @JsonProperty("last_page") int lastPage)`.
  - `class ApiException extends RuntimeException` with `(HttpStatus status, String message)`, plus factories `notFound(String)`, `conflict(String)`, `forbidden(String)`, `unprocessable(String field, String message)`.
  - `GlobalExceptionHandler` (`@RestControllerAdvice`) maps `ApiException` → its status; `MethodArgumentNotValidException` → 422 with `data.errors` = field → list of messages; `MaxUploadSizeExceededException` → 422 on field `file`; missing/unreadable body → 422; anything else → 500 with message "Something went wrong" (stack trace logged, not returned).
  - `Paging.of(int page, int perPage)` → `PageRequest` (1-based in, 0-based out; perPage clamped 1..50).
  - `EmbeddedPostgresConfig` (`@Configuration @Profile({"dev","test"})`) starts `EmbeddedPostgres` and exposes a `DataSource` bean. Properties: `app.embedded-db.port` (0 = random) and `app.embedded-db.data-dir` (blank = temp dir, cleaned). Dev: port `54329`, data dir `./data/pg`, keep data between runs. Test: random port, temp dir. Close it on shutdown.
  - `ApiTestBase` (abstract, `@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")`): has a `MockMvc mvc` and an `ObjectMapper json`; truncates every table except `flyway_schema_history` in `@BeforeEach` (`TRUNCATE ... RESTART IDENTITY CASCADE`, table list read from `information_schema`); and helpers that later tasks fill in (see Task 3).
- `application.yml`: `spring.jpa.open-in-view=false`, `spring.jpa.hibernate.ddl-auto=validate`, `spring.servlet.multipart.max-file-size=50MB`, `server.port=8080`, `spring.profiles.default=dev`, `app.admin-emails` (default empty), `app.storage.dir=./storage`.

- [ ] **Step 1: Write the failing test `EnvelopeIT`.** It uses a test-only `@RestController` (under `src/test`) with three endpoints: `/api/v1/test/ok` returns `ApiResponse.ok(Map.of("a",1))`, `/api/v1/test/missing` throws `ApiException.notFound("Nothing here")`, and `/api/v1/test/validate` takes a `@Valid` body `record Body(@NotBlank String name)`. Assertions:
  - `okIsEnveloped`: status 200, `$.status == "success"`, `$.data.a == 1`, `$.message == ""`, `$.meta` does not exist.
  - `notFoundIsEnveloped`: status 404, `$.status == "error"`, `$.message == "Nothing here"`.
  - `validationIs422WithFieldErrors`: POST `{"name":""}` → 422, `$.data.errors.name[0]` exists.
  - `pageHasSnakeCaseMeta`: an endpoint returning `ApiResponse.page(new PageImpl<>(List.of("x"), PageRequest.of(0, 20), 41))` → `$.data[0] == "x"`, `$.meta.current_page == 1`, `$.meta.per_page == 20`, `$.meta.total == 41`, `$.meta.last_page == 3`.
- [ ] **Step 2: Run** `cd backend && ./gradlew test --tests '*EnvelopeIT'`. Expected: compile failure (classes missing).
- [ ] **Step 3: Implement** the build files and every class listed in this task. `build.gradle.kts`: plugins `java`, `org.springframework.boot` 4.2.1, `io.spring.dependency-management` 1.1.7; `java.toolchain.languageVersion = 17`; import BOM `io.zonky.test.postgres:embedded-postgres-binaries-bom:18.7.0`; the dependencies from Tech Stack (embedded-postgres as `implementation`, because the dev profile uses it at runtime); `tasks.test { useJUnitPlatform() }`. Spring Boot 4 moved some test annotations' packages; take the import for `@AutoConfigureMockMvc` from the `spring-boot-starter-webmvc-test` jar.
- [ ] **Step 4: Run** `./gradlew test --tests '*EnvelopeIT'`. Expected: 4 tests PASS.
- [ ] **Step 5: Run** `./gradlew bootRun` and wait for "Started MarktInHomeApplication". Stop it. Expected: `backend/data/pg` exists and a second start reuses it.
- [ ] **Step 6: Commit** `git add backend && git commit -m "backend: gradle project, response envelope, embedded postgres"`

---

### Task 2: Full database schema (all of spec section 6)

**Files:**
- Modify: `backend/src/main/resources/db/migration/V1__schema.sql`
- Test: `backend/src/test/java/.../common/SchemaIT.java`

**Interfaces:**
- Produces: these tables, with columns exactly as spec section 6 lists them (enums as `VARCHAR` + `CHECK`, ids `BIGINT GENERATED ALWAYS AS IDENTITY`, `created_at TIMESTAMPTZ NOT NULL DEFAULT now()`, money `NUMERIC(12,2)`, nullable unique `legacy_id VARCHAR(128)` where the spec lists it):
  `users, device_tokens, access_tokens, password_reset_codes, parent_categories, child_categories, trademarks, products, product_images, product_colors, product_sizes, product_ratings, product_comments, favorites, recent_searches, advertisements, cart_items, orders, order_items, conversations, conversation_reads, messages, stories, groups, posts, post_media, post_reactions, post_comments, comment_likes, uploads`.
  - `password_reset_codes` (not in the spec table, needed by Task 3): `id, user_id → users ON DELETE CASCADE, code_hash VARCHAR(100), expires_at TIMESTAMPTZ, used_at TIMESTAMPTZ NULL, created_at`.
  - `users.role` CHECK in (`USER`,`ADMIN`), default `USER`; `users.status` CHECK in (`ONLINE`,`OFFLINE`), default `OFFLINE`; `users.email` unique on `lower(email)` (unique index on the expression); `users.password_hash` nullable (imported users have none).
  - `products.condition` CHECK in (`NEW`,`USED`); `products.avg_rating NUMERIC(3,2) NOT NULL DEFAULT 0`; `rating_count INT NOT NULL DEFAULT 0`; `discount NUMERIC(5,2) NOT NULL DEFAULT 0`; `price`, `last_price` NOT NULL with `CHECK (price >= 0)`.
  - `product_ratings.stars` CHECK 1..5.
  - `cart_items`: `quantity INT NOT NULL CHECK (quantity >= 1)`; `color`, `size` `VARCHAR(64) NOT NULL DEFAULT ''`, so the UNIQUE(user_id, product_id, color, size) also catches the "no color" case.
  - `orders.status` CHECK in (`PENDING`,`ACCEPTED`,`CANCELLED`); `latitude`, `longitude` `DOUBLE PRECISION NULL`; `total NUMERIC(12,2) NOT NULL`.
  - `conversations`: `CHECK (user_a_id < user_b_id)`, UNIQUE(user_a_id, user_b_id).
  - `messages.type` CHECK in (`TEXT`,`IMAGE`,`VIDEO`,`VOICE`,`FILE`,`CONTACT`,`LOCATION`); `post_media.type` in (`IMAGE`,`VIDEO`); `post_reactions.reaction` in (`LIKE`,`LOVE`,`HAHA`,`WOW`,`SAD`,`ANGRY`).
  - Foreign keys: child rows `ON DELETE CASCADE` from their parent (images, colors, sizes, ratings, comments, favorites, cart items, order items, post media and so on). `products.seller_id` and `orders.buyer_id`/`seller_id` are `ON DELETE RESTRICT`.
  - Indexes: every FK column, plus the spec 6.6 list, plus a GIN full-text index `to_tsvector('simple', name || ' ' || coalesce(keywords,''))` on products.
- Stage 1 creates every table now, including the chat, stories and groups tables; stage 2+ only adds code. Later schema changes go in new `V2__...` files, never edits to V1.

- [ ] **Step 1: Write the failing test `SchemaIT`** (extends `ApiTestBase`):
  - `allTablesExist`: query `information_schema.tables` where `table_schema='public'` and assert it contains all 30 names above.
  - `cartLineIsUnique`: plain JDBC inserts of a user, parent category, child category, product, then the same cart row twice → the second insert throws `DataIntegrityViolationException`.
  - `ratingOutOfRangeRejected`: inserting `stars = 6` throws.
- [ ] **Step 2: Run** `./gradlew test --tests '*SchemaIT'`. Expected: FAIL (tables missing).
- [ ] **Step 3: Write `V1__schema.sql`** per the Interfaces block.
- [ ] **Step 4: Run** `./gradlew test`. Expected: all PASS. If a dev database was created in Task 1, delete `backend/data/pg` once, because V1 changed.
- [ ] **Step 5: Commit** `git commit -m "backend: full relational schema (V1)"`

---

### Task 3: Accounts — register, login, logout, me, forgot/reset password, token auth

**Files:**
- Create: `user/User.java`, `user/Role.java`, `user/UserRepository.java`, `user/UserDto.java`, `user/UserController.java`
- Create: `security/SecurityConfig.java`, `security/TokenAuthFilter.java`, `security/TokenService.java`, `security/AccessToken.java`, `security/AccessTokenRepository.java`, `security/CurrentUser.java`
- Create: `auth/AuthController.java`, `auth/AuthService.java`, `auth/PasswordResetCode.java`, `auth/PasswordResetCodeRepository.java`, `auth/dto/{RegisterRequest,LoginRequest,AuthResponse,ForgotPasswordRequest,ResetPasswordRequest,UpdateMeRequest}.java`
- Modify: `support/ApiTestBase.java` (add helpers)
- Test: `auth/AuthIT.java`

**Interfaces:**
- Endpoints (all under `/api/v1`):
  - `POST auth/register` body `RegisterRequest(@NotBlank @Size(max=100) String name, @Email @NotBlank String email, @Size(min=8,max=72) String password, String phone)` → `AuthResponse(String accessToken, String tokenType = "Bearer", long expiresIn /* seconds, 7776000 */, UserDto user)`. A duplicate email (case-insensitive) → 422 on field `email` with "This email is already registered.". Emails are stored lower-cased and trimmed.
  - `POST auth/login` body `LoginRequest(@Email String email, @NotBlank String password, String deviceName)` → `AuthResponse`. Wrong email or password (or a user with null password_hash) → **401**, message "Email or password is incorrect.".
  - `POST auth/logout` (authenticated) → revokes the current token, `data: null`.
  - `POST auth/forgot-password` body `{email}` → always 200 `data: null` (doesn't reveal whether the email exists). If the user exists: create a random 6-digit code, store its BCrypt hash with a 15-minute expiry, and log `Password reset code for {email}: {code}` at INFO (dev has no SMTP; leave an `// stage 5: send email` seam in a `ResetCodeSender` interface with a `LoggingResetCodeSender` implementation).
  - `POST auth/reset-password` body `ResetPasswordRequest(@Email email, @Pattern("\\d{6}") code, @Size(min=8,max=72) password)` → `data: null`. A wrong, expired or used code → 422 on field `code` with "The code is invalid or has expired.". Success sets the password, marks the code used, and **revokes all of the user's tokens**.
  - `GET me` → `UserDto(long id, String name, String email, String phone, String address, String imageUrl, String role)`.
  - `PUT me` body `UpdateMeRequest(@NotBlank @Size(max=100) name, @Size(max=30) phone, @Size(max=500) address, @Size(max=1000) imageUrl)` → `UserDto`.
- Tokens: `TokenService.issue(User, String deviceName) → String` generates 32 random bytes as base64url and stores SHA-256(token) hex in `access_tokens` with `expires_at = now + 90 days`. `TokenService.authenticate(String raw) → Optional<User>` accepts only tokens that aren't revoked or expired; on use it sets `last_used_at` and slides `expires_at` to now + 90 days (at most once a minute per token). `revoke(String raw)`, `revokeAll(long userId)`.
- `TokenAuthFilter` reads `Authorization: Bearer <token>` and sets the authentication principal to `CurrentUser(long id, String email, Role role)`. Controllers take `@AuthenticationPrincipal CurrentUser me`.
- `SecurityConfig`: stateless, CSRF off. Public routes: `auth/register`, `auth/login`, `auth/forgot-password`, `auth/reset-password`, `GET /api/v1/categories`, `GET /api/v1/trademarks`, `GET /api/v1/ads`, `GET /api/v1/products/**`, `GET /api/v1/home`, `/files/**`, `/v3/api-docs/**`, `/swagger-ui/**`. Everything else is authenticated. Unauthenticated → 401 envelope with message "Please sign in again."; forbidden → 403 envelope. Write both from an `AuthenticationEntryPoint` / `AccessDeniedHandler` using the same JSON as `GlobalExceptionHandler`. Public GET routes still read the token when present, because `home`/`products` use it for favorites and recent searches.
- Admins: on register, and at startup for existing users, an email listed in `app.admin-emails` (comma-separated, case-insensitive) gets role `ADMIN`.
- `ApiTestBase` helpers: `String register(String email)` (name "Test User", password "password123", returns the token) and `RequestPostProcessor auth(String token)`.

- [ ] **Step 1: Write failing tests in `AuthIT`:**
  - `registerReturnsTokenAndUser`: `$.data.accessToken` not empty, `$.data.tokenType == "Bearer"`, `$.data.user.email == "a@x.com"` when registered with `"A@X.com "`, `$.data.user.role == "USER"`.
  - `duplicateEmailIs422`: registering `a@x.com` then `A@x.com` → 422, `$.data.errors.email[0] == "This email is already registered."`.
  - `loginWrongPasswordIs401WithMessage`: `$.status == "error"`, `$.message == "Email or password is incorrect."`.
  - `meNeedsToken`: `GET /api/v1/me` without a token → 401, `$.status == "error"`.
  - `revokedTokenGets401Envelope` (Review Focus 1): login, logout, then `GET me` with the same token → 401, response content type `application/json`, `$.message == "Please sign in again."`.
  - `updateMeChangesProfile`: `PUT me` with name "New Name", phone "0100", address "Cairo" → `$.data.name == "New Name"`; a following `GET me` shows the same.
  - `resetPasswordFlow`: forgot-password; read the code by calling the `ResetCodeSender` test double (use `@MockitoBean ResetCodeSender` and capture the code); reset with the new password "newpassword1" → 200; the old token now gets 401; login with the new password → 200; the same code a second time → 422 on `code`.
  - `adminEmailGetsAdminRole`: with `app.admin-emails=boss@x.com` in `application-test.yml`, registering `boss@x.com` gives `$.data.user.role == "ADMIN"`.
- [ ] **Step 2: Run** `./gradlew test --tests '*AuthIT'`. Expected: FAIL.
- [ ] **Step 3: Implement** everything in the Interfaces block.
- [ ] **Step 4: Run** `./gradlew test`. Expected: all PASS.
- [ ] **Step 5: Commit** `git commit -m "backend: accounts and bearer token auth"`

---

### Task 4: Uploads

**Files:**
- Create: `upload/Upload.java`, `upload/UploadRepository.java`, `upload/StorageService.java`, `upload/LocalStorageService.java`, `upload/UploadController.java`, `upload/UploadDto.java`, `upload/FilesWebConfig.java`
- Test: `upload/UploadIT.java`

**Interfaces:**
- `POST /api/v1/uploads` (authenticated, multipart, part name `file`) → `UploadDto(long id, String url, String contentType, long sizeBytes)`. `url` is a **server-relative path** `/files/{yyyy}/{MM}/{uuid}.{ext}`, because the emulator and the phone reach the PC at different addresses; the app prefixes its own host. Seeded or imported URLs that start with `http` are stored and returned unchanged.
- Allowed types: `image/jpeg`, `image/png`, `image/webp` (≤ 10 MB); `video/mp4`, `audio/mpeg`, `audio/mp4`, `audio/aac`, `application/pdf` (≤ 50 MB). Check the real bytes with a magic-number check for images, not just the header. Anything else → 422 on `file`: "This file type isn't allowed."; too big → 422 on `file`: "The file is too large.".
- `interface StorageService { StoredFile store(InputStream in, String extension, String contentType); }` returns `record StoredFile(String key, String url)`. `LocalStorageService` writes under `app.storage.dir`. `FilesWebConfig` serves `/files/**` from that directory (resource handler with a cache period of 1 day).

- [ ] **Step 1: Write failing tests in `UploadIT`:**
  - `uploadPngReturnsUrlThatServesTheFile`: upload a valid 1×1 PNG (bytes in the test) → 200, `$.data.url` starts with `/files/`; `GET` of that path returns the same bytes with `Content-Type: image/png`.
  - `textFileRejected`: `text/plain` → 422, `$.data.errors.file[0] == "This file type isn't allowed."`.
  - `fakePngRejected`: content type `image/png` with bytes `"hello"` → 422 on `file`.
  - `uploadNeedsAuth`: no token → 401.
  - Set `app.storage.dir` to a JUnit `@TempDir` via `@DynamicPropertySource`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test`. Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "backend: uploads with local storage"`

---

### Task 5: Catalog browsing — categories, trademarks, ads, products, home, recent searches

**Files:**
- Create: catalog entities and repositories (`ParentCategory`, `ChildCategory`, `Trademark`, `Advertisement`, `Product`, `ProductImage`, `ProductColor`, `ProductSize`, `RecentSearch`), `catalog/CatalogController.java` (categories, trademarks, ads), `catalog/ProductController.java`, `catalog/ProductService.java`, `catalog/ProductQuery.java`, `catalog/HomeController.java`, `catalog/HomeService.java`, `catalog/RecentSearchService.java`, `catalog/dto/*`
- Create: `dev/DevDataSeeder.java`
- Test: `catalog/CatalogIT.java`, `support/TestData.java` (builders that insert categories, products and so on through the repositories)

**Interfaces:**
- DTOs:
  - `ChildCategoryDto(long id, long parentId, String name, String imageUrl)`
  - `ParentCategoryDto(long id, String name, String imageUrl, int sortOrder, List<ChildCategoryDto> children)`
  - `TrademarkDto(long id, String name, String imageUrl)`
  - `AdDto(long id, String text, String imageUrl)`
  - `ProductSummaryDto(long id, String name, BigDecimal price, BigDecimal lastPrice, BigDecimal discount, String imageUrl /* first image or null */, BigDecimal avgRating, int ratingCount, String condition)`
  - `ColorDto(String name, String hex)`
  - `NamedRef(long id, String name)`; `UserRef(long id, String name, String imageUrl)`
  - `ProductDetailDto(long id, String name, String descriptionHtml, BigDecimal price, BigDecimal lastPrice, BigDecimal discount, String condition, List<String> images, List<ColorDto> colors, List<String> sizes, String keywords, TrademarkDto trademark, NamedRef parentCategory, NamedRef childCategory, UserRef seller, BigDecimal avgRating, int ratingCount, Integer myRating, boolean isFavorite, String shareUrl /* "marktinhome://product/{id}" */)`
  - `HomeDto(List<ParentCategoryDto> categories, List<AdDto> ads, List<ProductSummaryDto> topDeals, List<TrademarkDto> trademarks, List<String> recentSearches, List<HomeSectionDto> sections)` with `HomeSectionDto(NamedRef category /* parent */, List<ProductSummaryDto> products)`.
- Endpoints:
  - `GET categories` → `List<ParentCategoryDto>` ordered by `sortOrder`, then name; children by name.
  - `GET trademarks` → by name. `GET ads` → newest first.
  - `GET products?query=&parentCategoryId=&childCategoryId=&trademarkId=&sort=newest|top_deals|price_asc|price_desc&page=&perPage=` → paged `ProductSummaryDto`. Default sort is `newest`; `top_deals` is discount DESC, then newest. `query` matches the full-text index OR `name ILIKE %q%`. Filters combine with AND. An unknown `sort` → 422 on `sort`.
  - When `query` is non-blank and the caller is signed in, `RecentSearchService.record(userId, query)` stores the trimmed query (case-insensitive de-duplication moves it to the top) and keeps only the newest 20.
  - `GET products/{id}`: if `{id}` is all digits, look up by id; otherwise by `legacy_id`. Missing → 404 "Product not found.". `myRating` and `isFavorite` are filled when signed in; otherwise null/false. (Ratings and favorites tables are written in Task 6; here they read as empty.)
  - `GET home`: categories, ads, top 10 deals (discount > 0), all trademarks, the caller's recent searches (empty if anonymous), and one section per parent category with that category's 10 newest products (skip empty sections). The whole query count must stay bounded: fetch summaries for all sections in one query per section at most, with no per-product queries (use a JOIN FETCH or one `IN` query for first images).
- `DevDataSeeder` (`@Profile("dev")`, `ApplicationRunner`, runs only when `users` is empty): creates admin `admin@marktinhome.local` (ADMIN), seller `seller@marktinhome.local`, and buyer `buyer@marktinhome.local`, all with password `password123`. Then 3 parent categories (Electronics, Fashion, Home) with 3 children each, 3 trademarks, 3 ads, and 24 products spread over the children (sellers alternate between seller and admin). Each product gets 3 images `https://picsum.photos/seed/mih{n}-{k}/600/600`, 2 colors, 3 sizes, discounts 0–40%, and a short HTML description. It logs the three logins.

- [ ] **Step 1: Write failing tests in `CatalogIT`** (data via `TestData`):
  - `categoriesNestChildrenInOrder`: parents with sortOrder 2 and 1 → returned in order 1, 2, each with its children.
  - `productsFilterByChildCategoryAndPaginate`: 25 products in child A and 3 in child B; `?childCategoryId=A&perPage=10&page=3` → 5 rows, `$.meta.total == 25`, `$.meta.last_page == 3`.
  - `searchFindsByNameAndRecordsRecentSearch`: products "Red Shoes" and "Blue Hat"; a signed-in `?query=shoes` → 1 row named "Red Shoes"; then `GET home` → `$.data.recentSearches[0] == "shoes"`.
  - `topDealsSortByDiscount`: discounts 10, 40, 0 → `sort=top_deals` gives 40, 10, 0.
  - `productByLegacyId` (Review Focus 5): a product with legacy_id `-NabcXYZ123` → `GET products/-NabcXYZ123` gives 200 and the same `$.data.id` as `GET products/{id}`.
  - `unknownProductIs404`: `GET products/999999` → 404, `$.message == "Product not found."`.
  - `homeHasSectionsPerCategory`: 2 parent categories with products and 1 empty → `$.data.sections` has length 2.
  - `badSortIs422`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement** the entities, repositories, services, controllers and seeder.
- [ ] **Step 4: Run** `./gradlew test`. Expected: PASS. Then `./gradlew bootRun`; `curl http://localhost:8080/api/v1/home` returns seeded data.
- [ ] **Step 5: Commit** `git commit -m "backend: catalog browsing, home, dev seed data"`

---

### Task 6: Favorites, ratings, product comments

**Files:**
- Create: `catalog/ProductRating.java`, `catalog/ProductComment.java`, `catalog/Favorite.java` + repositories, `catalog/FavoriteController.java`, `catalog/RatingService.java`, `catalog/CommentService.java`, `catalog/dto/{RateRequest,RatingDto,CommentDto,CommentRequest}.java`; add endpoints to `ProductController`
- Test: `catalog/EngagementIT.java`

**Interfaces:**
- `GET favorites` → `List<ProductSummaryDto>`, newest favorite first. `POST favorites/{productId}` → `data: null`, idempotent (favoriting twice is 200, still one row). `DELETE favorites/{productId}` → `data: null`, idempotent. An unknown product → 404.
- `POST products/{id}/rating` body `RateRequest(@Min(1) @Max(5) int stars)` → `RatingDto(BigDecimal avgRating, int ratingCount, int myRating)`. Upserts the caller's rating, then recomputes `products.avg_rating` (2 decimals, HALF_UP) and `rating_count` in the same transaction. A seller rating their own product → 403 "You can't rate your own product.".
- `GET products/{id}/comments?page&perPage` → paged `CommentDto(long id, String body, String createdAt, UserRef user)`, newest first (public). `POST products/{id}/comments` body `CommentRequest(@NotBlank @Size(max=1000) String body)` → `CommentDto`.
- After this task, `ProductDetailDto.myRating`/`isFavorite` (Task 5) reflect real data.

- [ ] **Step 1: Write failing tests in `EngagementIT`:**
  - `favoriteIsIdempotentAndListed`: POST twice → `GET favorites` has 1 item; `GET products/{id}` shows `$.data.isFavorite == true`; after DELETE → false.
  - `ratingAveragesAndUpserts`: user1 rates 5 and user2 rates 4 → `$.data.avgRating == 4.50`, `ratingCount == 2`; user1 re-rates 3 → `avgRating == 3.50`, `ratingCount == 2`; `GET products/{id}` as user1 → `$.data.myRating == 3`.
  - `sellerCannotRateOwnProduct` → 403.
  - `ratingOutOfRangeIs422`: stars 0 → 422 on `stars`.
  - `commentsNewestFirstWithAuthor`: two comments → `$.data[0].body` is the second one, and `$.data[0].user.name == "Test User"`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test`. Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "backend: favorites, ratings, product comments"`

---

### Task 7: Cart

**Files:**
- Create: `cart/CartItem.java`, `cart/CartItemRepository.java`, `cart/CartService.java`, `cart/CartController.java`, `cart/dto/{AddToCartRequest,UpdateCartRequest,CartDto,CartItemDto}.java`
- Test: `cart/CartIT.java`

**Interfaces:**
- `CartItemDto(long id, ProductSummaryDto product, int quantity, String color, String size, BigDecimal lineTotal)`; `CartDto(List<CartItemDto> items, BigDecimal total, int count /* sum of quantities */)`. Totals use the product's **current** price.
- `GET cart` → `CartDto` (items oldest first).
- `POST cart` body `AddToCartRequest(@NotNull Long productId, @Min(1) @Max(99) int quantity, String color, String size)` → `CartDto`. A null color/size is stored as `""`. When the same (product, color, size) line exists, add to its quantity (capped at 99), using an upsert (`INSERT ... ON CONFLICT (user_id, product_id, color, size) DO UPDATE`) so two quick taps can't race into a constraint error. A color or size not offered by the product (when the product has any) → 422 on `color`/`size`. Adding your own product → 422 on `productId`: "You can't buy your own product.". An unknown product → 404.
- `PUT cart/{itemId}` body `UpdateCartRequest(@Min(1) @Max(99) int quantity)` → `CartDto`. `DELETE cart/{itemId}` → `CartDto`. Another user's item → 404.

- [ ] **Step 1: Write failing tests in `CartIT`:**
  - `addingSameLineTwiceMergesQuantity` (Review Focus 2): add qty 1 then qty 2 of the same product/color/size → 1 item, quantity 3, `count == 3`, `total == price * 3`.
  - `differentSizeIsSeparateLine`: same product, sizes "M" and "L" → 2 items.
  - `updateAndRemove`: PUT quantity 5 → `lineTotal == price * 5`; DELETE → items empty, `total == 0`.
  - `quantityZeroIs422` on PUT.
  - `cannotBuyOwnProduct` → 422 on `productId`.
  - `cannotTouchOthersCartItem`: user2 PUT on user1's item → 404.
  - `unknownSizeIs422`: product sizes ["S","M"], add size "XL" → 422 on `size`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test`. Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "backend: cart"`

---

### Task 8: Checkout and orders

**Files:**
- Create: `order/Order.java` (table `orders`), `order/OrderItem.java`, `order/OrderStatus.java`, `order/OrderRepository.java`, `order/OrderService.java`, `order/OrderController.java`, `order/dto/{CheckoutRequest,OrderDto,OrderItemDto}.java`
- Test: `order/OrderIT.java`

**Interfaces:**
- `CheckoutRequest(@NotBlank @Size(max=100) recipientName, @NotBlank @Size(max=30) phone, @Size(max=30) altPhone, @NotBlank @Size(max=500) address, Double latitude, Double longitude)`. Latitude must be in -90..90 and longitude in -180..180 when present; both or neither (otherwise 422 on `latitude`).
- `OrderItemDto(long productId, String name, String imageUrl, int quantity, BigDecimal unitPrice, String color, String size, BigDecimal lineTotal)`.
- `OrderDto(long id, String status, UserRef buyer, UserRef seller, String recipientName, String phone, String altPhone, String address, Double latitude, Double longitude, BigDecimal total, String createdAt, String decidedAt, List<OrderItemDto> items)`.
- `POST orders/checkout` → `List<OrderDto>`, one order per seller in the cart, each with its items; `unit_price` = the product price **at checkout**; `total` = sum of lines. Then the cart is emptied, all in one transaction. An empty cart → 422 on `cart`: "Your cart is empty.". (Push to sellers is stage 2; leave an `OrderEvents` interface with a no-op `orderPlaced(Order)` / `orderDecided(Order)` implementation.)
- `GET orders/mine?page&perPage` → paged `OrderDto` where buyer = me, newest first.
- `GET orders/incoming?status=PENDING|ACCEPTED|CANCELLED&page&perPage` → paged, seller = me, newest first; no `status` = all.
- `POST orders/{id}/accept` and `POST orders/{id}/cancel` → `OrderDto`; seller only. Sets `status` and `decided_at`. When the order isn't PENDING → 409 "This order was already handled.". When the caller isn't the seller → 404 "Order not found." (buyers included).
- `OrderDto` lists must load items without N+1 queries (fetch items for the page's order ids in one query).

- [ ] **Step 1: Write failing tests in `OrderIT`:**
  - `checkoutSplitsBySellerAndEmptiesCart`: the buyer adds products from seller A (2 lines) and seller B (1 line) → checkout returns 2 orders (A with 2 items, B with 1), each `status == "PENDING"`, totals correct; `GET cart` is then empty.
  - `orderKeepsPriceAtCheckout` (Review Focus 3): checkout at price 100; then update the product price to 150 through the repository; `GET orders/mine` still shows `unitPrice == 100.00`.
  - `emptyCartIs422`.
  - `sellerSeesIncomingAndAccepts`: seller A `GET orders/incoming?status=PENDING` → 1; accept → `status == "ACCEPTED"`, `decidedAt` set; incoming PENDING → 0.
  - `acceptingTwiceIs409` (Review Focus 4).
  - `otherUserCannotSeeOrDecideOrder` (Review Focus 4): the buyer calling accept on their own order → 404; seller B accepting seller A's order → 404.
  - `halfLocationIs422`: latitude only → 422 on `latitude`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test`. Expected: all tests in the project PASS.
- [ ] **Step 5: Manual smoke** with `./gradlew bootRun` and curl. Log in as `buyer@marktinhome.local`, add 2 seeded products, checkout, then log in as the seller and accept. Expected: matching JSON at each step. Swagger UI at `http://localhost:8080/swagger-ui/index.html` lists every endpoint.
- [ ] **Step 6: Commit** `git commit -m "backend: checkout and seller order handling"`
