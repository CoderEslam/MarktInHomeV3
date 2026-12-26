# Backend on MySQL/MariaDB (XAMPP) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Run the MarktInHome backend on the owner's XAMPP database (MariaDB 10.11, viewable in phpMyAdmin) instead of embedded PostgreSQL, configured through a `backend/.env` file the way the owner's TeacherOnline project does. The API, its JSON and its behaviour stay exactly the same, so the phone app needs no change.

**Architecture:**
- **Configuration.** `application.yml` imports `optional:file:.env[.properties]` and reads `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` from it.
- **Schema.** Flyway keeps owning the schema, but the five PostgreSQL migrations are replaced by one MariaDB `V1__schema.sql`. There is no real data to carry over.
- **Queries.** PostgreSQL-only SQL (upserts, `RETURNING`, `ILIKE`, full-text search, `AT TIME ZONE`, `FOR SHARE`, casts) is rewritten in portable MariaDB SQL. The dashboard's time-zone grouping moves into Java.
- **Tests.** Each Spring test context creates its own throwaway database in XAMPP and drops it when the context closes. This is how each context got a fresh embedded PostgreSQL before.

**Tech Stack:**
- Spring Boot 4.2.1, Java 17, JPA/Hibernate 7, Flyway.
- **`org.mariadb.jdbc:mariadb-java-client`** (version managed by Spring Boot), replacing `org.postgresql:postgresql`.
- **`org.flywaydb:flyway-mysql`** (covers MariaDB), replacing `flyway-database-postgresql`.
- `io.zonky.test:embedded-postgres` and its BOM are removed.

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md` (sections 6 and 7). This plan changes its database choice at the owner's request on 2026-12-26: "save database in XAMPP in phpmyadmin like TeacherOnline". The owner approved a full move to MySQL/MariaDB, with Flyway kept.
- **Reference project:** `C:\Users\3pillars\IdeaProjects\TeacherOnline` (`.env` plus `spring.config.import=optional:file:.env[.properties]`).
- **Earlier follow-ups:** `docs/superpowers/stage{1..5}-followups.md`.

## Global Constraints

- **Target database: XAMPP MariaDB 10.11 at `localhost:3306`, user `root`, empty password (XAMPP default).**
  - Use only SQL that MariaDB 10.11 runs.
  - Where a form also runs on MySQL 8, prefer it, because the owner hosts other projects on MySQL: `ON DUPLICATE KEY UPDATE c = VALUES(c)`, `LOCK IN SHARE MODE`, `INSERT ... ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id)` plus `SELECT LAST_INSERT_ID()` instead of `RETURNING`, and `UNION ALL` instead of `LATERAL`/`VALUES` rows.
- **`.env` (git-ignored) in `backend/`.** Its keys are exactly these:
  - `SPRING_DATASOURCE_URL=jdbc:mariadb://localhost:3306/marktinhome_db?createDatabaseIfNotExist=true`
  - `SPRING_DATASOURCE_USERNAME=root`
  - `SPRING_DATASOURCE_PASSWORD=`
  - `APP_ADMIN_EMAILS=admin@marktinhome.local`
  - `APP_FCM_CREDENTIALS_FILE=`
  - `TEST_DATASOURCE_URL=jdbc:mariadb://localhost:3306/`
  - `TEST_DATASOURCE_USERNAME=root`
  - `TEST_DATASOURCE_PASSWORD=`

  `backend/.env.example` carries the same keys with the same local defaults and no secrets, and **is** committed. `.gitignore` gets `.env`.
- **`application.yml`:**
  - `spring.config.import: optional:file:.env[.properties]`;
  - `spring.datasource.url/username/password: ${SPRING_DATASOURCE_URL}` etc. (password default empty);
  - `spring.datasource.hikari.connection-init-sql: SET time_zone = '+00:00'`;
  - `spring.jpa.properties.hibernate.jdbc.time_zone: UTC`.
  - Keep `ddl-auto: validate`.
  - No embedded database in any profile: delete `EmbeddedPostgresConfig` and the `app.embedded-db.*` settings.
- **Schema rules (one MariaDB `V1__schema.sql`; delete the five PostgreSQL files):**
  - Every table: `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci`.
  - Ids: `BIGINT AUTO_INCREMENT PRIMARY KEY`.
  - Every `TIMESTAMPTZ` becomes `DATETIME(6)`, holding UTC. `DEFAULT now()` becomes `DEFAULT CURRENT_TIMESTAMP(6)`.
  - Same tables, columns, CHECKs, foreign keys (with the same `ON DELETE` actions), uniques and indexes as V1–V5 combined, except:
    1. **`products.condition` is renamed `product_condition`**, because `condition` is reserved. The entity maps it with `@Column(name = "product_condition")`, and the JSON field stays `condition`.
    2. **Table `groups` is renamed `community_groups`**, because `groups` is reserved in MySQL 8. `@Table(name = "community_groups")`, with foreign keys updated.
    3. **Email uniqueness** is `UNIQUE KEY uq_users_email (email)`, which the `_ci` collation makes case-insensitive. Update `AuthService`'s constraint-name match to `uq_users_email`.
    4. **Case-sensitive columns** use `COLLATE utf8mb4_bin`: every `legacy_id`, `access_tokens.token_hash`, `password_reset_codes.code_hash`, `device_tokens.token` and `messages.client_id`.
    5. **Partial unique `(sender_id, client_id) WHERE client_id IS NOT NULL`** becomes a plain `UNIQUE (sender_id, client_id)`. NULLs don't collide.
    6. **Partial index `idx_products_live`** becomes `INDEX (seller_id, deleted_at, created_at)`.
    7. **The GIN full-text index is dropped.** Search uses `LIKE` (see below).
    8. `TEXT` bodies stay `TEXT`, except `products.description_html`, which is `MEDIUMTEXT`, since the API allows up to 20 000 characters.
- **Search (product search, user search, group search):**
  - The query is split on whitespace into words, at most 8.
  - Every word must appear (`LIKE '%word%'`) in `name`, or for products in `name` or `keywords`.
  - Matching is case-insensitive through the collation, and `%`, `_` and `\` in user input are escaped.
  - Results, ordering and paging are otherwise unchanged.
- **Dashboard:** the year, month and day totals are computed in Java, from the seller's ACCEPTED orders (`created_at`, `total`), converted with `ZoneId.of(tz)`. The `tz` validation, the response shape and the 500-location cap are unchanged. XAMPP's MariaDB has no time-zone tables, so `CONVERT_TZ` with named zones would return NULL.
- **Integrity errors:** `GlobalExceptionHandler` maps to 409 only for MariaDB/MySQL vendor codes **1062** (duplicate), **1451/1452** (FK parent/child) and **1216/1217**, read from the `SQLException` cause chain. Everything else stays a 500. Messages are unchanged.
- **Locks:** `PESSIMISTIC_WRITE` becomes `FOR UPDATE`, and `PESSIMISTIC_READ` and the cart's share lock become `LOCK IN SHARE MODE`. Every concurrency outcome a user sees must stay the same. These are the stage 1–5 rules:
  - cart add vs product delete;
  - double checkout;
  - admin category delete vs product insert;
  - post edit vs delete;
  - comment vs post delete.
- **Tests:**
  - **Fresh database per test context.** A `@Profile("test")` config creates `mih_test_<12 random hex>` through `TEST_DATASOURCE_*` (env, `.env` or the defaults above), points a Hikari `DataSource` at it, and drops it on context close.
  - **Table reset between tests.** `ApiTestBase` resets tables with `SET FOREIGN_KEY_CHECKS=0`, a `TRUNCATE` per table (from `information_schema.tables WHERE table_schema = DATABASE()`), then `SET FOREIGN_KEY_CHECKS=1`.
  - **Lock-wait checks.** The three `pg_stat_activity` lock-wait checks use `information_schema.INNODB_TRX WHERE trx_state = 'LOCK WAIT'`.
  - **PostgreSQL-only test SQL is rewritten:** `RETURNING`, `::`, `extract(epoch …)`, `interval '…'`, `bool_and`, `||`, `u::text` and `'2026-01-01T00:00:00Z'` literals.
  - **Before the suite.** If MariaDB isn't reachable, the suite fails fast with "Start MySQL in XAMPP (localhost:3306) before running the tests."
- **Every existing test keeps its intent.** A test may change its SQL or its setup, never what it proves. The suite ends with at least the 274 tests passing.
- **Process:**
  - Never run two Gradle builds at once, and never `./gradlew --stop`.
  - Never stop the owner's XAMPP MySQL, and never touch databases other than `marktinhome_db` and `mih_test_*`.
  - A backend may be running on port 8080 from a standalone jar; never stop it.
  - Never delete `backend/data/pg` (the owner decides).

## Review Focus

1. **Time round-trips in UTC whatever the PC's zone is** (the owner's PC is UTC+2). A timestamp written and read back is equal to the microsecond. An order at 23:30 Cairo on 31 Jan counts in January for `tz=Africa/Cairo`. Tests: Task 1 `instantRoundTripsInUtc`; Task 2 `DashboardIT.bucketsFollowTimeZone`.
2. **Case rules.** `Bob@X.com` and `bob@x.com` can't both register, while legacy ids `-Nab` and `-NAB` are different rows. Tests: Task 1 `emailUniqueIgnoresCase`, `legacyIdsAreCaseSensitive`.
3. **Concurrency outcomes are unchanged.** The existing race tests pass unchanged in what they assert: cart add vs delete, double checkout, category delete vs product insert, post edit/delete, comment vs post delete. Tests: the existing ITs, ported in Tasks 2–3.
4. **Upsert results.** Read markers only move forward. Insert-if-absent reports whether it inserted. A chat retry with the same `clientId` returns the same message. A second import changes nothing. Tests: Task 3 `ChatIT` (existing client-id and read tests), Task 4 `secondRunChangesNothing`.
5. **Search input.** `red lamp` finds "Red desk lamp" (words in any order, either field). `50%` and `a_b` match literally. An empty query behaves as before. Test: Task 2 `searchMatchesEveryWordAndEscapesWildcards`.

---

### Task 1: Foundation (driver, `.env`, MariaDB schema, test databases)

**Files:**
- Modify:
  - `backend/build.gradle.kts`;
  - `backend/.gitignore`;
  - `src/main/resources/application.yml`, `application-dev.yml`, `application-test.yml`;
  - `catalog/Product.java` (`product_condition`), `group/Group.java` (`community_groups`);
  - `common/GlobalExceptionHandler.java`;
  - `auth/AuthService.java` (constraint name);
  - `src/test/.../support/ApiTestBase.java`;
  - `common/SchemaIT.java`, `common/GlobalExceptionHandlerTest.java`.
- Create:
  - `backend/.env` (local values, never committed), `backend/.env.example`;
  - `src/main/resources/db/migration/V1__schema.sql` (MariaDB);
  - `src/test/.../support/TestDatabaseConfig.java`.
- Delete:
  - the five PostgreSQL migrations;
  - `common/EmbeddedPostgresConfig.java`.

**Interfaces:** Produces the schema, `TestDatabaseConfig`, the reset in `ApiTestBase`, and the column and table renames that Tasks 2–4 use in their SQL.

- [ ] **Step 1: Write the failing tests** (in `SchemaIT`, ported to MariaDB SQL):
  - `allTablesExist`, the same list as today with `community_groups`;
  - `instantRoundTripsInUtc`: write `Instant.parse("2026-01-31T21:30:00.123456Z")` into `orders.created_at` through JPA, read it back through JPA and through `SELECT created_at` (JDBC). It equals the original;
  - `emailUniqueIgnoresCase`: a duplicate in another case raises `DataIntegrityViolationException`;
  - `legacyIdsAreCaseSensitive`: two products with `-Nab` and `-NAB` both insert;
  - the existing unique cart line and stars CHECK tests.

  In `GlobalExceptionHandlerTest`, vendor codes 1062/1451/1452/1216/1217 give 409, and 1048 gives 500.
- [ ] **Step 2: Run** `./gradlew test --tests '*SchemaIT*' --tests '*GlobalExceptionHandlerTest*'` from `backend/`, with XAMPP MySQL running. Expected: FAIL.
- [ ] **Step 3: Implement** the Global Constraints' configuration, schema and test-database rules. Check the schema with `ddl-auto: validate` (context start).
- [ ] **Step 4: Run** the two classes plus `AuthIT` and `RealHttpIT`. Expected: PASS. Other ITs may still fail until Tasks 2–4; list them in the report.
- [ ] **Step 5: Start the dev backend against XAMPP.** Run `./gradlew bootJar -x test` (or the jar from the scratch build), then `java -jar … --spring.profiles.active=dev` on **port 8081** (`--server.port=8081`) so the running 8080 backend is untouched. Check:
  - Flyway creates `marktinhome_db`;
  - the dev seeders fill it;
  - `curl localhost:8081/api/v1/home` returns products;
  - the tables are visible in phpMyAdmin (list them with `SHOW TABLES`).

  Then stop only that 8081 process.
- [ ] **Step 6: Commit** `backend: run on MariaDB (XAMPP) with a .env file`. **Never commit `backend/.env`.**

### Task 2: Catalog, cart, orders, search, admin and dashboard SQL

**Files:**
- Modify:
  - `cart/CartItemRepository.java` (upsert);
  - `catalog/FavoriteRepository.java`, `ProductRatingRepository.java`, `ProductRepository.java` (`lockLiveShared`), `ProductService.java` (search);
  - `catalog/AdminCatalogService.java` (lock comments and race handling);
  - `dashboard/DashboardRepository.java`, `DashboardService.java`;
  - `link/LinkService.java`, only if needed.
- Tests: port `CatalogIT`, `CartIT`, `OrderIT`, `EngagementIT`, `SellerProductIT` (lock-wait check), `AdminCatalogIT` (lock-wait check and race comment), `DashboardIT`, `QueryCountIT`, `CheckoutVariantQueryTest`, `LinkControllerTest`. Add `CatalogIT.searchMatchesEveryWordAndEscapesWildcards`.

**Interfaces:** Consumes Task 1's schema and renames. Produces no new API.

- [ ] **Step 1: Write the new search test** (Review Focus 5). Run it and the listed ITs. Expected: the new test and the PostgreSQL-SQL ITs FAIL.
- [ ] **Step 2: Rewrite each query** under the Global Constraints. The dashboard loads the seller's ACCEPTED `(created_at, total)` rows once per request, with no query per bucket, and groups them in Java. For the admin category delete vs product insert race, keep the 409 outcome and readable message on InnoDB, where a child insert takes a shared lock on the parent row. Update the code comment to describe InnoDB, not PostgreSQL.
- [ ] **Step 3: Run** the listed tests. Expected: PASS, and `QueryCountIT`'s query counts unchanged.
- [ ] **Step 4: Commit** `backend: catalog, cart, orders and dashboard on MariaDB`.

### Task 3: Chat, groups, stories, presence and push SQL

**Files:**
- Modify:
  - `chat/ConversationReadRepository.java` (advance: forward-only, keep the moved/not-moved result);
  - `chat/ConversationRepository.java` (`insertIfAbsent` result; `touch` with NULL-safe greatest);
  - `chat/MessageRepository.java` (`insertUnlessDuplicate`: no `RETURNING`, no casts; same-`clientId` retry returns the existing id);
  - `chat/ChatService.java` (user search);
  - `chat/ws/PresenceService.java` (bind `Timestamp`/`Instant`, not `OffsetDateTime`);
  - `group/CommentLikeRepository.java`, `GroupRepository.java` (search, table name), `PostReactionRepository.java`;
  - `notification/DeviceTokenRepository.java`.
- Tests: port `ChatIT`, `ChatSocketIT`, `PresenceStartupIT`, `GroupIT`, `PostIT`, `PostCommentIT` (lock-wait check), `StoryIT`, `PushIT`, and any other remaining IT outside the importer.

- [ ] **Step 1: Run** the listed ITs. They fail on PostgreSQL SQL; note which.
- [ ] **Step 2: Rewrite each query.** Where an `int` result is read, such as affected rows for insert-if-absent or read-advance, make the meaning explicit and test it. MariaDB's affected-rows count for `ON DUPLICATE KEY UPDATE` is 1 for an insert, 2 for an update and 0 for no change, unless `useAffectedRows` is configured. Choose one and say which in the report.
- [ ] **Step 3: Run** the listed tests. Expected: PASS.
- [ ] **Step 4: Commit** `backend: chat, groups and push on MariaDB`.

### Task 4: Importer, docs and the full suite

**Files:**
- Modify:
  - `importer/CatalogImport.java`, `SocialImport.java`, `FirebaseImporter.java` (the `community_groups` lookup);
  - `backend/README.md`: the database is XAMPP MariaDB through `.env`. Remove "stop the backend first", since a database server allows both, and describe phpMyAdmin;
  - `docs/superpowers/stage5-followups.md`: the import command keeps `dev,import`.
- Tests: port `CatalogImportTest`, `SocialImportTest`, `ImportIdempotencyTest`.

- [ ] **Step 1: Run** the importer tests. They fail on PostgreSQL SQL.
- [ ] **Step 2: Rewrite the importer SQL:**
  - `ON DUPLICATE KEY UPDATE` with `id = LAST_INSERT_ID(id)` for ids;
  - `UPDATE … RETURNING` becomes UPDATE then SELECT;
  - `LATERAL (VALUES …)` becomes `UNION ALL`;
  - `CAST(? AS timestamptz)` is replaced by binding `Timestamp`/`Instant` values (UTC);
  - keep every skip, every rollback and every count meaning, including the conditional comment upsert (a key reused by the other kind is a skip).
- [ ] **Step 3: Run the full suite** `./gradlew test`. Expected: all pass, with at least 274 tests and 0 failures. Report the count from the XML results.
- [ ] **Step 4: Commit** `backend: Firebase importer on MariaDB, docs`.
