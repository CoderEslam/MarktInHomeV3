# MarktInHome rebuild: Compose app + Spring Boot backend + relational database

Date: 2026-12-25 · Status: approach approved by owner; design awaiting owner review

## 1. Intent

MarktInHome is a marketplace Android app (buyers, sellers, an admin catalog, chat and a social "groups" area). Today it is a Java/XML app that talks straight to Firebase Realtime Database. The owner wants:

1. The app rebuilt in Kotlin with Compose, using the Glint library (`io.github.isllamm:glint`) to polish the UI.
2. A Java Spring Boot backend that replaces Firebase Realtime Database as the server.
3. A relational database designed from the current Firebase data.

The point is a maintainable product with a real server: data the server owns and validates, proper relations instead of duplicated JSON, and no secrets in the APK.

## 2. Goals, non-goals, anti-goals

**Goals**
- The new app talks **only** to the Spring Boot backend. Firebase stays only for push delivery (FCM), and existing Firebase Storage image URLs stay valid as plain links.
- A PostgreSQL schema that covers everything the current app stores (section 6).
- Feature parity with the current app, delivered in stages (section 9).
- A best-effort importer that copies a Firebase Realtime Database JSON export into PostgreSQL. **The old app has no real users** (owner, 2026-12-25), so there is no cutover day, write freeze or forced update; the import just brings the existing demo data across.
- Everything runs **locally** for now (owner): backend + embedded PostgreSQL on this PC, the app on the emulator or the phone over Wi-Fi.
- The Compose app follows the developer's own architecture (section 8), so it reads as if the developer wrote it.

**Non-goals**
- iOS release. The app is Compose Multiplatform so iOS stays possible, but only Android is built and tested now.
- Payments (PayPal is in the old dependencies but never used).
- Group membership / private groups (today every user sees every group; keep that).
- Google sign-in (the old one was half-built and never created a user). Email + password only for now.
- Changing the old app. It stays in `app/` untouched until the new one reaches parity.
- Production deployment, real email sending, a domain/HTTPS, and Android App Links verification. The `prod` profile and S3 storage are written as config-ready code paths but not deployed.

**Anti-goals (would make this a failure even if it works)**
- Any secret in the app (the old FCM server key is in the APK).
- Plain-text passwords anywhere (the old app stores them in `User/{uid}/password`).
- Clients that download whole tables and filter on the phone (the old app does this for orders, products and groups).
- A generic "AI clean architecture" app instead of the developer's own patterns.
- Glint effects on every widget; it is 0.1.x and experimental, so it is for highlights only.

## 3. Constraints

- Machine: Windows, JDK 17 installed, no Docker, no PostgreSQL, no Maven. Android SDK 35-37, a Samsung phone (Android 17) and emulators available.
- Glint 0.1.2: Compose Multiplatform, needs Kotlin ≥ 2.4 and Android API ≥ 23, every effect behind `@ExperimentalGlintApi`, built against Compose Multiplatform 1.11. Shader effects fall back below Android 13.
- Verified available on Maven Central (2026-12-25): Kotlin 2.5.0, Compose Multiplatform 1.13.0, Glint 0.1.2, Koin 4.2.2, Ktor 3.6.3, multiplatform-settings 1.3.0, Coil 3.7.0, Spring Boot 4.2.1. Voyager's latest stable is 1.1.0-beta03; compatibility with Compose Multiplatform 1.13 must be checked first (risk, section 10).
- The developer's `ApiUtil` helpers treat **only HTTP 200** as success, so the backend returns **200 with a body for every success**, including creates and deletes.
- The developer's latest app (ResturantKMP, `C:\Users\3pillars\StudioProjects\ResturantKMP`, last commit 2026-12-24) parses every response as `ApiBaseResponse<T>{status, data, message}` and validation errors as `{"status":"error","data":{"errors":{"field":["msg"]}},"message":"..."}` (its `ApiErrors.kt`). The backend uses exactly this envelope so that code is reused unchanged.
- The developer's WebSocket client sends the token in `Sec-WebSocket-Protocol: bearer,<token>`, so the backend's WebSocket handshake must read it from there and echo the `bearer` subprotocol.
- The old app's minSdk is 21; the new one is 23 because of Glint.

## 4. Approaches considered

| Approach | Trade-off | Decision |
|---|---|---|
| **A. App talks only to Spring Boot** (Firebase kept for FCM) | Most work: auth, uploads and live chat move to the server. The relational DB becomes the single source of truth. | **Chosen** by the owner. |
| B. App keeps Firebase; Spring Boot runs beside it with a synced copy | Less server work, but two sources of truth and sync bugs; the relational DB is just a mirror. | Rejected. |
| C. Rewrite only the app; keep Firebase as the server | Fastest, but drops the backend and relational DB the owner asked for. | Rejected. |

Other calls (proposed by Claude, accepted with approach A): PostgreSQL, Flyway migrations, server-side accounts with BCrypt + JWT, live chat over WebSocket, server sends FCM via the HTTP v1 API, uploads through the backend, staged delivery.

## 5. Repository layout

```
MarktInHomeV3/
├── app/                 old Java app (untouched)
├── backend/             Spring Boot service (own Gradle build)
├── compose-app/         new Compose Multiplatform project (own Gradle build)
│   ├── composeApp/      UI, ViewModels, DI
│   ├── data/            Ktor client, API services, repo implementations, settings
│   └── domain/          RequestState, StatusCode, ApiBaseResponse, models, repo interfaces, use cases
├── tools/firebase-import/   one-time importer (lives in backend as a Spring profile, see 7.6)
└── docs/superpowers/specs/  this document
```

Each of `backend/` and `compose-app/` is an independent Gradle build with its own wrapper, so the old app's build is not affected.

## 6. Relational database (PostgreSQL)

Conventions: `id BIGINT GENERATED ALWAYS AS IDENTITY` primary keys; `created_at TIMESTAMPTZ NOT NULL DEFAULT now()`; money as `NUMERIC(12,2)`; every table that comes from Firebase keeps a nullable unique `legacy_id VARCHAR` with the old Firebase key so the importer is repeatable and old share links (product/group ids in URLs) still resolve. Enums are stored as `VARCHAR` with a `CHECK` constraint.

### 6.1 Users and devices

| Table | Columns | Notes / old Firebase source |
|---|---|---|
| `users` | id, legacy_id (Firebase uid), name, email UNIQUE, password_hash, phone, address, image_url, role (`USER`,`ADMIN`), status (`ONLINE`,`OFFLINE`), last_seen_at, created_at | `User/{uid}`. `password` is never stored; importer hashes the old plain text. `token` moves to `device_tokens`. |
| `device_tokens` | id, user_id → users, token UNIQUE, platform, updated_at | `User/{uid}/token` (one per device instead of one per user) |
| `access_tokens` | id, user_id → users, token_hash UNIQUE, device_name, last_used_at, expires_at, revoked_at | new: one row per signed-in device, so logout / "sign out everywhere" can revoke it |

### 6.2 Catalog

| Table | Columns | Old source |
|---|---|---|
| `parent_categories` | id, legacy_id, name, image_url, sort_order INT | `parents/{pushId}` (`order` was a string) |
| `child_categories` | id, legacy_id, parent_id → parent_categories, name, image_url | `children/{pushId}` (`PushIdParents`) |
| `trademarks` | id, legacy_id, name UNIQUE, image_url | `Trademark/{pushId}` |
| `products` | id, legacy_id, seller_id → users, child_category_id → child_categories, trademark_id → trademarks NULL, name, description_html, price, last_price, discount NUMERIC(5,2), condition (`NEW`,`USED`), keywords TEXT, avg_rating NUMERIC(3,2), rating_count INT, created_at, updated_at | `product/{id}`. Parent category comes from the child; copied category/trademark **names are dropped** (joins instead). `totalPercentage` becomes avg_rating + rating_count, kept up to date by the server. |
| `product_images` | id, product_id → products, url, position | `images` was a stringified list |
| `product_colors` | id, product_id → products, name, hex, position | `colors` + `colorsName` strings |
| `product_sizes` | id, product_id → products, label, position | `sizes` string |
| `product_ratings` | PK(product_id, user_id), stars SMALLINT 1–5, created_at | `Rate/{productId}/{uid}` |
| `product_comments` | id, product_id, user_id, body, created_at | `commentsProduct/{productId}/{id}` |
| `favorites` | PK(user_id, product_id), created_at | `Favorite/{uid}/{productId}` |
| `recent_searches` | id, user_id, query, searched_at | `recentSearch/{uid}` (comma-joined string → rows; keep last 20 per user) |
| `advertisements` | id, legacy_id, text, image_url, created_by → users, created_at | `Advertisement/{pushId}` |

Search: a PostgreSQL full-text index over `products.name || keywords` (plus `ILIKE` fallback).

### 6.3 Cart and orders

| Table | Columns | Old source |
|---|---|---|
| `cart_items` | id, user_id, product_id, quantity INT, color, size, created_at; UNIQUE(user_id, product_id, color, size) | `Cart/{uid}/{uid:productId}`. The product snapshot (price, name, images) copied into the cart is dropped; price is read live. |
| `orders` | id, legacy_id, buyer_id → users, seller_id → users, status (`PENDING`,`ACCEPTED`,`CANCELLED`), recipient_name, phone, alt_phone, address, latitude, longitude, total, created_at, decided_at | `Orders/{sellerUid}/{id}` (pending) **and** `RecentOrder/{id}` (accepted) become one table with a status. Cancelled orders were deleted before; now kept with status `CANCELLED`. |
| `order_items` | id, order_id → orders, product_id → products, quantity, unit_price (snapshot at checkout), color, size | Old orders were one product each; checkout now makes **one order per seller** with several items. |

The seller dashboard (yearly/monthly charts, total money, order map) is computed by SQL over `orders`/`order_items` where status = `ACCEPTED`.

### 6.4 Chat and stories

| Table | Columns | Old source |
|---|---|---|
| `conversations` | id, user_a_id, user_b_id (user_a_id < user_b_id), last_message_at, UNIQUE(user_a_id, user_b_id) | `chatList/{uid}/{otherUid}` (written twice before) |
| `conversation_reads` | PK(conversation_id, user_id), last_read_message_id | replaces `seen` flags |
| `messages` | id, legacy_id, conversation_id, sender_id, type (`TEXT`,`IMAGE`,`VIDEO`,`VOICE`,`FILE`,`CONTACT`,`LOCATION`), body TEXT, media_url, reply_to_id → messages NULL, deleted_at NULL, created_at | `chats/{a}/{b}/{id}` (stored once, not twice). "Delete for everyone" sets deleted_at. |
| `stories` | id, user_id, image_url, created_at, expires_at (= created_at + 24h) | `Stories/{uid}/{id}` |

### 6.5 Groups (social)

| Table | Columns | Old source |
|---|---|---|
| `groups` | id, legacy_id, owner_id → users, name, details, image_url, cover_url, created_at | `Groups/{id}` |
| `posts` | id, legacy_id, group_id → groups, author_id → users, body, created_at, updated_at | `Groups/{id}/Posts/{postId}` (no longer nested, so reading groups doesn't download posts) |
| `post_media` | id, post_id, url, type (`IMAGE`,`VIDEO`), position | `meme` stringified list |
| `post_reactions` | PK(post_id, user_id), reaction (`LIKE`,`LOVE`,`HAHA`,`WOW`,`SAD`,`ANGRY`) | `Likes/{postId}/{uid}`. The exact reaction set is taken from the old app's reaction picker. |
| `post_comments` | id, post_id, user_id, parent_comment_id → post_comments NULL, body, created_at | `commentsGroup/{g}/{p}/{id}` and `ReplyOnComments/{g}/{commentId}/{id}` (a reply is a comment with a parent; one level deep) |
| `comment_likes` | PK(comment_id, user_id) | `LikesOnComments/{commentId}/{uid}` |

### 6.6 Files

| Table | Columns |
|---|---|
| `uploads` | id, owner_id → users, url, content_type, size_bytes, created_at |

Indexes: every foreign key; `products(child_category_id)`, `products(seller_id)`, `products(discount DESC)`, `orders(seller_id, status, created_at)`, `orders(buyer_id, created_at)`, `messages(conversation_id, id DESC)`, `stories(expires_at)`, `posts(group_id, created_at DESC)`.

## 7. Backend (`backend/`)

### 7.1 Stack
Java 17 (installed; Spring Boot 4's baseline. Changed from 21 during planning to avoid toolchain downloads), Spring Boot 4.2.1, Gradle 8.14.3 Kotlin DSL build, Spring Web MVC, Spring Data JPA (Hibernate), Spring Security (resource server with JWT), Spring WebSocket, Flyway, PostgreSQL driver, Bean Validation, springdoc-openapi (Swagger UI), Firebase Admin SDK (FCM only). Tests: JUnit 5 + Spring Boot Test with **embedded PostgreSQL** (`io.zonky.test:embedded-postgres`), because Docker is not installed. Local run uses the same embedded PostgreSQL through a `dev` profile, so nothing needs installing; a `prod` profile reads a real PostgreSQL URL from environment variables.

### 7.2 Structure
Package `com.doubleclick.marktinhome`, organized by feature: `auth`, `user`, `catalog` (categories, trademarks, products, ratings, comments, favorites, search), `ads`, `cart`, `order`, `dashboard`, `chat`, `story`, `group`, `upload`, `notification`, `common` (errors, security, config), `importer`. Each feature has `controller`, `service`, `repository`, `entity`, `dto`. DTOs are Java records; entities never leave the service layer.

### 7.3 API rules
- Base path `/api/v1`. JSON. **Every success is HTTP 200** with the envelope `{"status": "success", "data": <payload>, "message": "..."}` (creates return the created object in `data`; deletes return `data: null`).
- Errors use the same envelope with `status: "error"` and real status codes: 401 (not signed in / token revoked), 403, 404, 409, **422** for validation with `data.errors` = `{field: [messages]}`, matching what ResturantKMP's `ApiErrors.kt` reads. `message` is user-readable text.
- Lists are paged: `?page=1&perPage=20` → `{"status":"success","data":[...rows],"message":"","meta":{"current_page":1,"per_page":20,"total":123,"last_page":7}}`, the exact shape ResturantKMP's `parseOrdersPage` reads (`data/remote/OrderResponses.kt`). DTO fields are camelCase; only `meta` uses snake_case.
- Example endpoints (the plan lists them all): `POST /auth/register`, `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout`, `POST /auth/forgot-password`; `GET /me`, `PUT /me`; `GET /home` (categories, ads, top deals, recent searches, trademarks, products per category in one call); `GET /products?query=&childCategoryId=&parentCategoryId=&trademarkId=&sort=`; `GET /products/{id}`; `POST /products/{id}/rating`; `GET|POST /products/{id}/comments`; `GET|POST|DELETE /favorites`; `GET|POST|PUT|DELETE /cart`; `POST /orders/checkout`; `GET /orders/mine`, `GET /orders/incoming`, `POST /orders/{id}/accept|cancel`; `GET /dashboard/stats?year=`; `GET /conversations`, `GET /conversations/{id}/messages`; `GET|POST /stories`; `GET|POST /groups`, `GET|POST /groups/{id}/posts`, `PUT /posts/{id}/reaction`, `GET|POST /posts/{id}/comments`; `POST /uploads` (multipart).
- Product ids in share links: `/products/{id}` accepts either the new numeric id or the old Firebase key (`legacy_id`), so old shared links keep working.

### 7.4 Auth and roles
- Register/login with email + password, BCrypt hashes. Login returns `data: {accessToken, tokenType: "Bearer", expiresIn, user}`.
- **No refresh tokens**, following ResturantKMP: one long-lived opaque bearer token per device (random 256-bit value, stored hashed in `access_tokens`, 90 days, sliding: each use extends it). Logout revokes it. Any 401 on an authenticated call makes the app sign out through its `SessionExpiry` pattern. (Claude's call, to match the developer's latest code; JWT + refresh was dropped.)
- Forgot password: creates a one-time 6-digit code (15 min) and sends it by email. With no SMTP configured (the local setup), the code is written to the backend log; the app's reset screen takes email + code + new password.
- Roles: `USER` can buy, sell (create/edit own products), chat, post. `ADMIN` additionally manages categories, trademarks and ads. The first admin is set by an env variable (`APP_ADMIN_EMAILS`); the importer marks those emails as admin. (Today anyone can do everything; this closes that hole.)
- Ownership checks on the server: only a product's seller edits it, only an order's seller accepts it, only a post's author edits it, only a group's owner edits the group.

### 7.5 Real-time chat and notifications
- WebSocket endpoint `/ws`, plain WebSocket with JSON frames (not STOMP), token read from `Sec-WebSocket-Protocol: bearer,<token>`. Frames: `{type: "message" | "typing" | "read" | "presence", ...}`. Sending a message also works over REST (`POST /conversations/{userId}/messages`) so uploads and retries are simple; the server pushes the saved message to both users' sockets.
- Online/offline status comes from open sockets.
- Push: the server sends FCM via the HTTP v1 API using a Firebase service-account file (path from env, never committed) for new chat messages, new orders (to seller) and order decisions (to buyer). The app registers its FCM token with `POST /me/devices`.

### 7.6 Files
`POST /uploads` (multipart, images ≤ 10 MB, video/voice/files ≤ 50 MB) stores files through a `StorageService` interface. `dev`: local folder `backend/storage/` served at `/files/**`. `prod`: an S3-compatible implementation selected by config. Old Firebase Storage URLs are kept as-is in the database.

### 7.7 Firebase importer
A `import` Spring profile / command: `java -jar backend.jar --spring.profiles.active=import --import.file=export.json`. Reads a Realtime Database JSON export (Firebase console → Realtime Database → ⋮ → Export JSON), maps every node in section 6 by `legacy_id`, is safe to run twice (upserts), and prints a report of rows imported and records skipped (with reasons, e.g. a cart item pointing at a deleted product). **Passwords are not imported** (owner's choice): imported users get no usable password and set one through "forgot password". The old plain-text `password` field is ignored and never stored. Because there are no real users, the importer is best-effort: it imports what maps cleanly, skips and reports the rest, and does not need to be perfect on malformed legacy records.

## 8. Compose app (`compose-app/`)

### 8.1 Architecture (copied from the developer's latest project, ResturantKMP)
The reference is `C:\Users\3pillars\StudioProjects\ResturantKMP` (newest, by the developer, same shape of app: catalog, cart, orders, addresses, notifications). The eslam-skill SynQare files are older; where they differ, ResturantKMP wins. Before writing each layer the builder opens the matching ResturantKMP file and reproduces it.

- Compose Multiplatform project, Android target now (iOS target present but not built).
- Modules and packages, mirroring ResturantKMP:
  - `domain` → `com.doubleclick.domain`: `RequestState`, `StatusCode`, `ApiBaseResponse`, `ServerMessage`, `model/`, `repo/XRepo.kt` (interfaces), `usecase/XUseCase.kt`.
  - `data` → `com.doubleclick.data`: `HttpClientConnection.kt`, `SettingsManager.kt`, `Constants.kt` (`BASE_URL = "${HOST}api/v1/"`), `SessionExpiry.kt`, `SessionRevoker.kt`, `PushRegistration.kt`, `String.kt`, `remote/XApiService.kt` + `ApiErrors.kt`, `repo/XRepoImpl.kt`.
  - `composeApp` → `com.doubleclick.marktinhome`: `BaseViewModel.kt`, `core/di/AppModule.kt`, `core/session/`, `core/extension/`, `theme/`, `utils/`, `ui/components/`, and `ui/<area>/<screen>/` with `XScreen.kt`, `XState.kt`, `XEvent.kt`, `XViewModel.kt`.
- Call chain: `XApiService(client)` → `XRepo`/`XRepoImpl` → `XUseCase` → ViewModel. Every call is `suspend fun x(..., response: (RequestState<ApiBaseResponse<T>>) -> Unit)` that first emits `RequestState.Loading`, then the result of `client.getApiResponseSync`/`postApiResponseSync`/....
- ViewModels: ResturantKMP's `BaseViewModel<State, Event>(initialState)` (Voyager `ScreenModel`, `stateOnStart { }`, `updateState { it.copy(...) }`, `onEvent`). State is a data class with plain fields (`isLoading`, `error`, `message`, paging fields), not `RequestState` in state.
- DI: one Koin `appModule` registering `single { XApiService(get()) }`, `single<XRepo> { XRepoImpl(get()) }`, `single { XUseCase(get()) }` per area, plus ViewModels as ResturantKMP registers them.
- Session: `SettingsManager` stores token + user; 401 → `SessionExpiry` → app root clears session and goes to the start screen.

### 8.2 Libraries
Kotlin 2.5.0, Compose Multiplatform 1.13.x, Material 3, Voyager (navigator, screenModel, koin, tab navigator, transitions), Koin 4.2, Ktor 3.6 (core, OkHttp engine on Android, content negotiation, logging, websockets), kotlinx.serialization, kotlinx.datetime, multiplatform-settings, Coil 3 (images + video frames), Glint 0.1.2 (+ glint-sensors), Firebase Messaging (Android only, for receiving push), Google Maps Compose (checkout location and seller order map), CameraX + ML Kit barcode (QR scan), a Compose rich-text editor library for product descriptions (`compose-rich-editor`), media3 ExoPlayer (videos, voice notes).

### 8.3 Glint use (highlights only)
- `AutoSkeleton` for loading states of home, product page, lists (replaces the old shimmer libraries).
- `RollingNumber` for cart total, order totals, dashboard money.
- `Modifier.pop` on favorite and like; `pressScale` on primary buttons; `shake` on wrong login.
- `rememberConfettiState().celebrate()` after a successful checkout.
- `aurora`/`meshGradient` on onboarding and the login header; `liquidGlass` on the home search bar over the ad slider; `TypewriterText` for onboarding titles.
- Respect Reduce Motion (Glint does by default).

### 8.4 Screens (parity map)
Onboarding (4 pages) → Login / Register / Forgot password → Main shell with bottom tabs **Home, Cart, Groups, Profile**, a top search bar and a drawer of parent categories → Product list screens (parent category with child tabs, search results, trademark, top deals) → Product detail (image pager, HTML description, colors/sizes, quantity, add to cart, favorite, rating, share link, comments) → Cart → Checkout (address, phones, map pin) → My orders → Seller: incoming orders (accept/cancel) and dashboard (charts, totals, map) → Favorites → Profile (edit, avatar, QR, scan QR, logout) → Admin: categories, sub-categories, trademarks, ads; product editor with images, colors, sizes, keywords and rich-text description → Chat list with stories row, all users, chat (text, image, video, voice, file, contact, location, reply, delete, seen, typing) → Story viewer / add story → Groups list, create group (3 steps), group page with posts, create/edit post, post detail with reactions and comments/replies. Share links: the app shares `marktinhome://product/{id}` and `marktinhome://group/{id}` and handles them, plus the old `https://www.market.doubleclick.com/...` links through an unverified intent filter (Android shows a chooser). Verified App Links wait until there is a real domain. The app's `Constants.HOST` points at the PC's LAN address in debug (as ResturantKMP's `LOCAL_HOST` does) so the phone can reach the local backend.

## 9. Delivery stages

Each stage ends with backend tests passing, the app building, and the stage's flows run on the emulator.

1. **Foundation + shopping:** backend skeleton, full Flyway schema (all of section 6), auth, users, catalog read APIs, cart, checkout, orders, uploads; app skeleton (reference files, DI, navigation, theme, Glint), onboarding, auth, home, product lists, product detail, cart, checkout, my orders, profile; seller incoming orders.
2. **Chat + stories + push:** WebSocket, conversations, messages, media, stories, FCM.
3. **Groups:** groups, posts, media, reactions, comments, replies, comment likes.
4. **Selling and admin tools + dashboard:** product editor, categories/trademarks/ads admin, seller dashboard, QR show/scan.
5. **Data import + polish:** best-effort importer run against the owner's Firebase export, share links, final polish.

## 10. Risks

- **Voyager vs Compose Multiplatform 1.13:** Voyager's newest stable is 1.1.0-beta03. If it doesn't work with Compose Multiplatform 1.13, pin Compose Multiplatform to the newest version Voyager supports that still satisfies Glint (Kotlin ≥ 2.4); if none does, raise it with the owner before switching navigation.
- **Glint is 0.1.x**, tested by its author only on emulators. Keep effects isolated so they can be removed quickly.
- **Firebase export quality:** the old data has inconsistent shapes (e.g. legacy products with `Image`/`TotalRating` keys, replies read from the wrong path). The importer skips and reports these rather than crashing.
- **Glint vs the developer's toolchain:** ResturantKMP is on Kotlin 2.1.10 / Compose Multiplatform 1.7.3; this project needs Kotlin ≥ 2.4 for Glint, so library versions are chosen fresh (section 8.2), not copied from ResturantKMP. Code patterns are copied; versions are not.
- **FCM service account:** push needs the owner to download a service-account JSON from the Firebase console; until then the backend logs pushes instead of sending them.

## 11. Left to the builder

Exact endpoint list and DTO fields; Flyway file split; theme colors (start from the old app's blue palette `#003C8F`/`#0077B6`); which reaction icons; pagination sizes; test data seeding for `dev`; exact Glint presets.
