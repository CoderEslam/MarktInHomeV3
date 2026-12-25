# Stage 1 — decisions made during the build, and follow-ups

Branch `rebuild/stage-1`. Backend: `backend/` (Spring Boot 4.2.1, Java 17). App: `compose-app/` (Compose Multiplatform 1.11.1, Android).
Every task was built by a subagent, reviewed, fixed where needed, and then checked again by a whole-branch review and one fix wave per part.

## Rulings (decisions taken on the owner's behalf; rework any that are wrong)

### Backend
1. **Test endpoints:** EnvelopeIT's test endpoints use a registered user's token. SecurityConfig has no test-only route. Cost if wrong: one test edit.
2. **Temporary permit-all:** Task 1 had a permit-all security config, which Task 3 removed. Cost if wrong: none now.
3. **Unknown routes:** these return a 404 in the JSON envelope ("Not found.").
4. **Password-reset codes, fixed beyond the plan.** Issuing a new code invalidates the older ones. A code burns after 5 wrong attempts, enforced under a row lock; migration `V2__reset_code_attempts.sql` adds the counter. Cost if wrong: one extra column.
5. **Admin role on registration, accepted for local use only.** An email listed in `app.admin-emails` becomes ADMIN on registration without email verification. **This must be fixed before any deployment:** promote only verified or existing accounts. Cost if wrong: on a deployed server, anyone could claim the admin email.
6. **Price meaning:** `price` is the selling price the buyer pays. `lastPrice` is the original price shown struck through (`lastPrice >= price`). `discount` = (lastPrice − price) / lastPrice × 100. Taken from the old app's cart and adapters.
7. **Backend final fix wave** (after the whole-branch review):
   - error dispatches no longer answer 401 (405/415/500 keep their real status);
   - a series of inputs that crashed with 500 or showed the wrong field error now return proper 422s;
   - timestamps use one format (`yyyy-MM-dd'T'HH:mm:ss.SSS'Z'`), and checkout deletes only the cart lines it locked;
   - an empty cart total is 0.00;
   - a recent search is recorded on page 1 only, and page numbers are clamped;
   - the generated-password log line is gone, and `imageUrl` is validated;
   - there is no default `dev` profile (`bootRun` sets dev explicitly);
   - multipart uploads are capped at 52 MB / swallow 64 MB.
8. **Deferred from the backend final review:** order events must fire after commit before stage 2 adds push. Rate limiting, the account-enumeration timing, and admin-on-register are deployment gates.

### App
1. **Developer style:** the app follows the owner's `eslam-skill`. The newest project (ResturantKMP) wins over the skill's older SynQare snippets, as the owner asked.
2. **Plan amended with the backend's contract facts:**
   - nullable optional fields (explicit JSON nulls);
   - the fixed timestamp format;
   - `PUT me` replaces the whole profile;
   - uploads accept jpeg/png/webp only, so images are re-encoded to JPEG;
   - 405 and 415 never sign the user out.
3. **Versions:** Compose Multiplatform 1.11.1 (not 1.13), Coil 3.4.0, AGP 8.13.2, compileSdk 37. Newer versions need AGP 9.1+, which would force splitting `composeApp` away from ResturantKMP's structure. 1.11 is also the version Glint is built against. Cost if wrong: an AGP 9 migration later.
4. **Builds:** JVM target 17 in every module. Never run `installDebug`, because it installs on every connected device, including the owner's phone.
5. **Code layout follows ResturantKMP, not the plan's invented paths:**
   - API helpers live in `data/Utils.kt`;
   - shopping screens live under `ui/user/MainScreen.kt`, `ui/user/tabs/` and `ui/user/screens/<area>/`;
   - icons are Feather via `theme/AppIcons.kt`;
   - each tab has its own Navigator with `RootResettableTab`, and screens push inside their tab.
6. **Session:** the app-root session pattern (`LocalRestartApp`, `key(session)`, `SessionExpiredHandler`) is copied in full. Logout follows ResturantKMP: the server revoke is fire-and-forget, the session is cleared, and the app restarts immediately.
7. **Users and logging:**
   - `User.phone`, `address` and `imageUrl` are nullable;
   - DEBUGMODE logging stays on for development, but the Authorization header is sanitized and `auth/*` bodies are never logged.
8. **Errors:** every screen shows errors only through `getErrorMessage(isError = true)` / `toErrorDisplay`, and there is one shared 422 field-error helper.
9. **Onboarding text:** "Easy to handle", "Everything in one place", "Fast and safe delivery", "What you want, at home". The old app titled only pages 1 and 4, and those titles had typos.
10. **ViewModels:** `koinScreenModel` (per-screen scope) is used for shopping screens that can be pushed more than once. The Screen-extension + `rememberScreenModel(tag)` pattern is the documented way to host several ViewModels of one type in one navigator, because Voyager 1.1.0-beta03 has no tag in `koinScreenModel`.
11. **Phone run:** the end-to-end run on the phone used `adb reverse tcp:8080` with a temporary `HOST=127.0.0.1`, to avoid changing Windows Firewall. The committed `HOST` is the emulator address.
12. **App final fix wave** (after the whole-branch review):
    - backgrounding crash fixed: screens hold only `java.io.Serializable` params; the order is passed as JSON;
    - the logout revoke now really authenticates: `DefaultRequest` no longer appends a second empty `Bearer`;
    - home skeleton stand-ins are not clickable;
    - a comment can't be double-posted;
    - the cart badge refreshes;
    - "Use my location" times out after 15 s;
    - all project compiler warnings are removed;
    - `CancellationException` is rethrown in `Utils.kt`.

## Incident — owner's personal photo (local only)
During the phone run, a subagent mis-tapped in the photo picker and uploaded one of the owner's personal photos as a test avatar to the **local** backend. The photo never left the PC. The subagent saw it in one screenshot.

Cleanup, verified:
- the screenshot and the stored file were deleted;
- `backend/storage/` now holds only the test image;
- no images are committed;
- the screenshot temp file `/sdcard/s.png` was removed from the phone.

One orphan `uploads` row remains in the local dev database; deleting `backend/data/pg` resets the whole dev DB.

## Owner actions before any release
- Restrict the Google Maps key (copied from the old app into `composeApp/src/androidMain/res/values/maps.xml`) by package `com.doubleclick.marktinhome.compose` and signing SHA in Google Cloud.
- Fix admin-on-register (backend ruling 5), and add rate limiting on login and forgot-password.
- Gate `DEBUGMODE` / `HOST` on the build type. Set `allowBackup` to false, or exclude the token prefs from backup.
- Move order events to after-commit before adding push (stage 2).

## Known residual issues (pre-existing, user-visible; worth tickets)
- **Tab selection after restore:** after Android kills and restores the app, the bottom-bar tab objects lose their identity. No tab shows as selected, and re-tapping a tab doesn't reset it. Fix: make the tabs `data object`s, or compare tabs by `key`.
- **Same-class screens share a key:** two screens of the same class on one stack share Voyager's default key, so there is no slide transition between them and their saveable state is shared. Fix: `override val key = uniqueScreenKey`.
- **Stale order details after restore:** after process death, order details rebuild from the JSON snapshot, which can show an already-decided order as Pending. There is no GET-by-id endpoint yet.

## Deferred minor items (none blocks stage 1)

**Backend**
- **Test gaps:**
  - the 500 handler, unreadable body, `Paging.of` clamping, missing part, and path-variable mismatch;
  - SchemaIT checks with `contains`, with no tests for `lower(email)`, CHECK constraints or the no-color cart line;
  - auth: wrong or expired code, 403 handler, public GET with a bad token, null password hash, sliding expiry; the concurrency test doesn't assert each request;
  - uploads: jpeg/webp, oversize, the uploads row;
  - search: keywords and tsvector, LIKE escaping, trademark filter, combined filters;
  - QueryCountIT only runs anonymously and doesn't assert the status;
  - engagement: concurrent favorite, 404s, anonymous detail, comment paging;
  - cart: an omitted color, executor shutdown;
  - orders: `decidedAt` null uses `doesNotExist`.
- **Hygiene:**
  - `gradlew` is committed without the exec bit;
  - add a `.gitattributes` rule `*.sql eol=lf` (Flyway checksums);
  - the embedded DataSource isn't pooled;
  - a stale postgres on port 54329 gives an unclear error;
  - the TypeMismatch/Multipart → 422 mapping can mask server bugs.
- **Schema and data:**
  - no CHECK on discount (0..100) or `avg_rating` (0..5);
  - stage 4: `order_items` RESTRICT means deleting a product needs soft-delete or a 409;
  - stage 5: `users.name` NOT NULL vs the importer.
- **Search:** `ILIKE` can't use the GIN index (needs a trigram index); the recent-search record has a race; `substring` can split a surrogate pair; dead `findById` / null-seller code.
- **Uploads:** no magic-byte check for mp4/pdf/audio; a file is orphaned if the commit fails after save; `ApiErrorController` can return 406 for non-JSON Accept headers.
- **Validation and messages:** the short-password message is the default Bean Validation text; "Something went wrong." vs the plan's text; `messageFor(422)` has no `data.errors` (latent).
- **Smaller code issues:**
  - a recent search isn't recorded for `page <= 0`;
  - the bootRun system property overrides `SPRING_PROFILES_ACTIVE`;
  - the plan doc still says `profiles.default=dev`;
  - running from the IDE needs `-Dspring.profiles.active=dev`;
  - `FOR UPDATE` could be `FOR NO KEY UPDATE`;
  - `summariesOf` is public;
  - `@Modifying` without `clearAutomatically`;
  - the coordinate error isn't merged with `@Valid` errors.

**App**
- **Build and setup:**
  - unused or legacy dependencies: the lifecycle version, compose plugins on data/domain, `ktor-client-serialization`, domain → `ktor-client-core`, `uiTooling`;
  - `.gitignore` is missing keystore and google-services entries;
  - atomicfu 0.26.1 was copied from ResturantKMP;
  - stale or misplaced comments (androidDebug, iosX64, Laravel);
  - iOS stubs (picker, share) are uncompiled.
- **Core and infrastructure:**
  - `SettingsManager.getObject` leaks a listener per call;
  - the `imageUrl` check only tests for an "http" prefix;
  - `TestScreenModels` key collision;
  - `Utils.toError`'s `runCatching` swallows cancellation;
  - `App.kt` prints Koin init errors with `println`;
  - the ImagePicker: `runCatching` swallows cancellation, uses the Default rather than IO dispatcher, doesn't recycle bitmaps, skips EXIF below API 24, and continues after a failed bounds decode.
- **Tests:**
  - `ErrorMessageTest` has no RED run;
  - auth test gaps: onboarding finish flag, double submit, non-field register error, email carried to reset;
  - Home: the refresh intermediate state, `MainViewModel`, query-param omission; `FakeCatalogRepo` uses the production `Home.Sample`;
  - product in-flight tests use the unconfined dispatcher;
  - orders: stale response after a chip switch, the `OrderUpdates` path, dismiss while deciding, refresh keeping rows;
  - the C2 logout test should be deterministic and add an explicit-token case;
  - `ScreenSerializationTest` only writes, never reads back.
- **Auth and onboarding UI:**
  - the login email regex can reject unusual addresses;
  - the Show/Hide label has no context;
  - offscreen onboarding titles are read by TalkBack, and the dots have no semantics;
  - the onboarding Next button uses `state.page`;
  - `compose.material` (M2) is required by the BottomSheetNavigator;
  - auth double-submit guards sit inside `launch` (they work today).
- **Home and catalog UI:**
  - menu contrast over dark ads;
  - price and percent formatting isn't locale-aware and shows no currency;
  - empty title bars on some screens;
  - duplicate strings;
  - AdSlider when the list shrinks;
  - the drawer error isn't cleared on reload;
  - the category title is empty while loading, and brand lists are titled "Products";
  - the keyboard isn't hidden when you search;
  - the category list is refetched on every open;
  - comments use their own paging instead of `Pager`.
- **Product page:**
  - star semantics;
  - comment dates show raw UTC;
  - `fromHtml` isn't remembered;
  - pager dot contrast;
  - the `marktinhome://` share link isn't clickable in messengers;
  - add-to-cart is merged into ProductViewModel (the reference has an AddToCartViewModel).
- **Favorites:** the reappear window after a removal; pull-to-refresh is dropped during a quiet reload; no reload when the app returns to the foreground.
- **Cart and checkout:**
  - confetti replays when you re-enter the tab;
  - concurrent row mutations can arrive out of order;
  - the badge triggers a second GET;
  - `mapsAvailable` isn't remembered;
  - the map camera resets zoom;
  - a 404 on remove leaves the row;
  - a lost checkout response shows "cart empty" (no idempotency key).
- **Orders:**
  - order dates aren't locale-aware;
  - accessibility on the map and status badge;
  - a clickable Card contains buttons;
  - `OrderAction.kt` mixes types;
  - `id.toInt()` narrowing;
  - an orphaned KDoc;
  - the order JSON is pretty-printed into the saved Bundle;
  - no fallback for a corrupt order payload.
- **Profile:** the avatar sends `""` but edit sends `null`; duplicate strings; a blank name shows as a snackbar; `getMe` is unused.
