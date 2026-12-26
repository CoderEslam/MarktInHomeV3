# Stage 5 Compose App (share links and polish) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:**
- **Links from outside:** a share link tapped in another app opens the right screen in MarktInHome. That covers the new `marktinhome://` links and the old app's `https://www.market.doubleclick.com/...` links.
- **Old QR codes:** these now open too.
- **Polish:** the small open items from stages 3–4 that a user would notice are fixed.

**Architecture:**
- The stage 4 `QrRouter` becomes the one parser for every link and code shape. Its `QrTarget` gains `Post` and `Legacy`.
- A new Link chain resolves old Firebase keys through `GET links/{kind}/{key}`: `LinkApiService` → `LinkRepo`/`LinkRepoImpl` → `LinkUseCase`.
- `OpenLinkScreen` shows a loader while it resolves, then replaces itself with the target.
- Incoming Android intents reach a new `LinkNavigation` holder. It is the same pattern as stage 2's `PushNavigation`, and `MainScreen` opens what it holds once someone is signed in.

**Tech Stack:** unchanged from stage 4. No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md`, sections 7.3, 8.4 (share links) and 9 (stage 5).
- **API contract:** `docs/superpowers/plans/2026-12-26-stage5-backend.md` (Task 2: `GET links/{kind}/{key}` → `{"kind":"product","id":12}`; 404 "This link doesn't point to anything in MarktInHome.").
- **Earlier rulings and open items:** `docs/superpowers/stage{3,4}-followups.md`.

## Global Constraints

- **eslam-skill binds every task.** Before writing each kind of file, open the closest existing file in `compose-app/` and reproduce its pattern:
  - `ChatApiService.getUser` → `ChatUseCase` for the Link chain;
  - `PushNavigation` and its use in `MainScreen` for `LinkNavigation`;
  - the stage 4 `ScanQrViewModel` for `OpenLinkViewModel`.

  The rules:
  - The call chain is `XApiService` → `XRepo`/`XRepoImpl` → `XUseCase` → `BaseViewModel<State, Event>` → Screen.
  - API functions have the shape `suspend fun x(..., response: (RequestState<...>) -> Unit)`, emitting `Loading` first.
  - API services, repos and use cases are Koin `single`; ViewModels are `factory`, with `parametersOf` for arguments.
  - No new architecture.
- **Compose Multiplatform:** shared code goes in `commonMain`. Only `MainActivity` and the manifest are Android-specific.
- **Rules carried from stages 2–4 (all binding):**
  - every new screen has Serializable params plus `uniqueScreenKey`, and is listed in `ScreenSerializationTest`;
  - errors are shown only through `getErrorMessage` / `toErrorDisplay`;
  - strings go in `strings.xml`;
  - Feather icons through `AppIcons`;
  - touch targets ≥ 48dp;
  - global flows use `DROP_OLDEST` with a buffer of 16;
  - tests use `TestScreenModels.tearDown()` and the subscriber-count guard;
  - writes run in `withContext(NonCancellable)`, with the in-flight flag set before `launch`.
- **Link shapes `QrRouter.parse` accepts.** The text is trimmed. The scheme and host are case-insensitive; the path is not.
  - `marktinhome://user/{n}` → `User(n)`; `product/{n}` → `Product("n")`; `group/{n}` → `Group("n")`; `group/{g}/post/{n}` → `Post(n)`. Here `{n}` is a positive number.
  - `marktinhome://{kind}/{key}`, `marktinhome://group/{g}/post/{key}`, and the same shapes under `https://www.market.doubleclick.com/` (also `http://`, and also the host without `www.`) → `Legacy(kind, key)`. This applies when `{key}` is not a positive number but matches `[A-Za-z0-9_:-]{1,128}`. The old post link `https://www.market.doubleclick.com/{groupKey}/{postKey}` → `Legacy("post", postKey)`. `kind` is one of `user|product|group|post`.
  - Old QR codes: `{uid}/chat` → `Legacy("user", uid)`; `{groupKey}/group` → `Legacy("group", groupKey)`. Both keys must match the key pattern.
  - A query string or fragment on a web link is ignored. Anything else, including `.../NoUrl`, `%`-escapes, extra path parts, or keys outside the pattern → `Unknown`.
  - `QrTarget.Group(id: String)` stays, but the parser now produces it only for numeric ids. Old group keys go through `Legacy`.
- **What opens:**
  - `User` → `ChatScreen`;
  - `Product` → `ProductScreen`;
  - `Group` → `GroupScreen`;
  - `Post` → `PostScreen`;
  - `Legacy` → `OpenLinkScreen(kind, key)`. It calls `LinkUseCase.resolve`, then `replace`s itself with the numeric target.
    - A 404 shows "This link doesn't point to anything in MarktInHome." with a Back button.
    - Other errors show the error with Retry.
    - A user link that resolves to me shows "This is your own code." (the existing `qr_own_code` string).
- **Incoming intents:**
  - `MainActivity` sends `intent.data` (on create without saved state, and in `onNewIntent`) to `LinkNavigation.onOpened(url: String)`. That function sets `pending` only when `QrRouter.parse` is not `Unknown`.
  - It ignores `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`, and clears `intent.data` after handling, as `handleNotificationTap` does with extras.
  - `MainScreen` opens `pending` in the Home tab (`tabNavigator.current = HomeTab; HomeTab.open(screen)`), then clears it.
  - Sign-out clears `LinkNavigation.pending`, in the same place `PushSync.onSignedOut` clears `PushNavigation`.
- **Manifest:** on `MainActivity`, two `VIEW` + `DEFAULT` + `BROWSABLE` intent filters:
  - `scheme="marktinhome"` with hosts `user`, `product` and `group`;
  - `scheme="https"`/`"http"` with hosts `www.market.doubleclick.com` and `market.doubleclick.com`, with no `autoVerify` (spec 8.4: Android shows a chooser).
- **Process:**
  - never run two Gradle builds at once, and never run `./gradlew --stop`;
  - install with `adb -s emulator-5554 install -r`, never `installDebug`;
  - never touch the owner's phones (`9ec70f68`, `R5CX73Y3DLV`);
  - before every emulator tap, check that the foreground package is `com.doubleclick.marktinhome`; if not, stop and report;
  - never stop or restart the controller's backend.

## Review Focus

1. **A link tapped while signed out** waits until sign-in, then opens. A link arriving while the app is open opens on top of the current tab. A rotation or a return from Recents doesn't open it again. Tests: Task 3 `linkWaitsForSignIn`, `signOutDropsPendingLink`; the Recents and rotation guards are checked by the reviewer against `MainActivity`.
2. **Old keys with `:`, `-` and `_`** (`uidA:1650000000000`, `-Nabc_12`) parse to `Legacy`. A key with `/`, `..`, `%2F` or a `?` inside the path parts is `Unknown` and never reaches a request path. Test: Task 2 `QrRouterTest` table.
3. **A resolve that returns 404, or fails and is retried,** shows the right message, and Retry sends one request. Tests: Task 1 `LinkContractTest`; Task 3 `OpenLinkViewModelTest.goneShowsMessage`, `retryResolvesOnce`.
4. **Scanning an old `{uid}/chat` code** opens that user's chat once. Scanning my own old code shows "This is your own code.". Tests: Task 3 `OpenLinkViewModelTest.ownUserShowsOwnCode`; Task 2 `ScanQrViewModelTest.legacyCodeOpensResolver`.
5. **The polish fixes don't regress their screens.** Each fix in Task 4 comes with its own test.

---

### Task 1: Link chain (data → domain)

**Files:**
- Create: `data/.../remote/LinkApiService.kt`, `data/.../repo/LinkRepoImpl.kt`, `domain/.../repo/LinkRepo.kt`, `domain/.../usecase/LinkUseCase.kt`, `domain/.../model/ResolvedLink.kt`
- Modify: `core/di/AppModule.kt`
- Test: `composeApp/src/commonTest/.../links/LinkContractTest.kt` (uses the stage 4 `contract/MockApi.kt`)

**Interfaces:**
- Produces:
  - `@Serializable data class ResolvedLink(val kind: String, val id: Long)`;
  - `suspend fun LinkUseCase.resolve(kind: String, key: String, response: (RequestState<ApiBaseResponse<ResolvedLink>>) -> Unit)`.
- The request is `GET links/{kind}/{key}`. The key is a path segment, URL-encoded by Ktor's path building, as other services do.

- [ ] **Step 1: Write the failing tests:**
  - `resolveReadsKindAndId`: the request is `GET .../links/group/uidA:1650000000000`. The JSON `{"status":"success","data":{"kind":"group","id":7},"message":""}` → `ResolvedLink("group", 7)`.
  - `goneIs404`: a 404 → `RequestState.Error` with `StatusCode.NotFound` and the server message.
- [ ] **Step 2: Run them.** Run `./gradlew :composeApp:testDebugUnitTest --tests '*LinkContractTest*'` from `compose-app/`. Expected: FAIL.
- [ ] **Step 3: Implement** the chain and the Koin `single` entries.
- [ ] **Step 4: Run the tests.** Expected: PASS.
- [ ] **Step 5: Commit.** `compose-app: link resolution chain`

### Task 2: One parser for links and codes

**Files:**
- Modify: `core/qr/QrRouter.kt` (`QrTarget` gains `data class Post(val id: Long)` and `data class Legacy(val kind: String, val key: String)`), `ui/user/UserNavigation.kt` (`replaceWithQrTarget` handles `Post` and `Legacy`), `ui/user/screens/qr/scan/ScanQrViewModel.kt` (`Post` and `Legacy` set `open` like `Group`)
- Create: `ui/user/screens/link/{OpenLinkScreen, OpenLinkState, OpenLinkEvent, OpenLinkViewModel}.kt`, but in this task only the screen class with its params `(kind: String, key: String)`, so navigation compiles. Task 3 fills it in.
- Test: `qr/QrRouterTest.kt` (extend the table), `qr/ScanQrViewModelTest.kt`

**Interfaces:**
- Produces: `QrRouter.parse(text): QrTarget` with the shapes in Global Constraints; `OpenLinkScreen(kind: String, key: String)`.

- [ ] **Step 1: Write the failing tests.** Add these rows to the `QrRouterTest` table:
  - `"marktinhome://group/1/post/3"` → `Post(3)`;
  - `"marktinhome://group/-Nabc_12"` → `Legacy("group","-Nabc_12")`;
  - `"https://www.market.doubleclick.com/product/-Nprod123"` → `Legacy("product","-Nprod123")`;
  - `"HTTPS://Market.DoubleClick.com/product/5"` → `Product("5")`;
  - `"https://www.market.doubleclick.com/group/uidA:1650000000000?x=1"` → `Legacy("group","uidA:1650000000000")`;
  - `"https://www.market.doubleclick.com/uidA:1650000000000/-Npost:1650000000001"` → `Legacy("post","-Npost:1650000000001")`;
  - `"uidA/chat"` → `Legacy("user","uidA")`;
  - `"uidA:1650000000000/group"` → `Legacy("group","uidA:1650000000000")`;
  - `"https://www.market.doubleclick.com/product/NoUrl"` → `Unknown`;
  - `"https://evil.com/product/5"` → `Unknown`;
  - `"https://www.market.doubleclick.com/product/a%2Fb"` → `Unknown`;
  - `"marktinhome://group/../x"` → `Unknown`;
  - `"marktinhome://group/1/post/x/y"` → `Unknown`.

  Also add `ScanQrViewModelTest.legacyCodeOpensResolver`: `"uidA/chat"` sets `open = Legacy("user","uidA")` with no request. Remove the old row expecting `"marktinhome://group/abc"` → `Group("abc")`; it now expects `Legacy("group","abc")`.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.** `"NoUrl"` is `Unknown` because the old app ignored it. Update the scanner screen's "not ours" text only if it still says the old codes are unsupported.
- [ ] **Step 4: Run all tests.** Run `./gradlew :composeApp:testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit.** `compose-app: one parser for share links and QR codes, old shapes included`

### Task 3: Opening links (resolver screen and incoming intents)

**Files:**
- Create: `core/link/LinkNavigation.kt`; fill in `ui/user/screens/link/OpenLink*`
- Modify:
  - `androidMain/AndroidManifest.xml`;
  - `androidMain/.../MainActivity.kt`;
  - `ui/user/MainScreen.kt`;
  - the sign-out place that clears `PushNavigation` (`core/push/PushSync.kt`);
  - `core/di/AppModule.kt` (`factory { OpenLinkViewModel(...) }`);
  - `composeResources/values/strings.xml`;
  - `ScreenSerializationTest`.
- Test: `links/OpenLinkViewModelTest.kt`, `links/LinkNavigationTest.kt`

**Interfaces:**
- Consumes: Task 1 `LinkUseCase.resolve`; Task 2 `QrRouter.parse`, `QrTarget`, `replaceWithQrTarget`, `OpenLinkScreen`.
- Produces:
  - `object LinkNavigation { val pending: MutableStateFlow<QrTarget?>; fun onOpened(url: String) }`;
  - `OpenLinkState(isLoading, error, gone: Boolean, ownCode: Boolean, open: QrTarget?)`.

- [ ] **Step 1: Write the failing tests:**
  - `OpenLinkViewModelTest`:
    - `resolvesToTarget`: product → `open = Product("12")`; group → `Group("7")`; post → `Post(3)`; user → `User(4)`.
    - `goneShowsMessage`: 404 → `gone = true`, no `open`.
    - `retryResolvesOnce`: an error, then two quick Retry events → one more request.
    - `ownUserShowsOwnCode`: resolving to my user id → `ownCode = true`, no `open`.
  - `LinkNavigationTest`:
    - `unknownIsIgnored`;
    - `linkWaitsForSignIn` (`onOpened` while signed out keeps `pending`);
    - `signOutDropsPendingLink`.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.**
  - `OpenLinkScreen` resolves on start. It shows a centred progress indicator, then either `replace`s with the target or shows the gone, own-code or error UI with Back and Retry. Use the stage 4 empty/error components.
  - Add the manifest filters and the `MainActivity` handoff, and wire `MainScreen` next to the push handling.
- [ ] **Step 4: Run all tests and build.** Run `./gradlew :composeApp:testDebugUnitTest :composeApp:assembleDebug`. Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 5: Manual check on the emulator, if one is running and the controller's backend is up.** Otherwise say so in the report.
  - Run `adb -s emulator-5554 shell am start -a android.intent.action.VIEW -d "marktinhome://product/1"`: the product opens.
  - Run the same with `"https://www.market.doubleclick.com/product/NoUrl"`: the app does not open a screen, but the chooser may show.
- [ ] **Step 6: Commit.** `compose-app: open share links and old links from outside the app`

### Task 4: Polish from the stage 3–4 open lists

**Files:** the screens named below. Each fix has its own test in that screen's existing test class.

- [ ] **Step 1: Write a failing test for each fix:**
  1. **Feed scroll flag** (stage 3, still open): the scroll-to-top flag is cleared when the scroll is interrupted, so a later return doesn't jump to the top. Test `scrollFlagClearsWhenInterrupted` in the feed/group ViewModel test.
  2. **Groups list post count** (stage 3): deleting a post updates that group's count in the Groups list without a reload, using the existing post-change flow. Test `deletedPostLowersGroupCount`.
  3. **Keywords** (stage 4): a comma becomes a space instead of being removed (`"a,b"` → `"a b"`, with no double spaces). Test `commaBecomesSpace` in the product editor test.
  4. **Admin edits reach Home and the editor** (stage 4): Home's categories, trademarks and ads, and the product editor's category and trademark lists, reload when `AdminCatalogUpdates` emits. Tests `homeReloadsAfterAdminChange`, `editorListsReloadAfterAdminChange`.
  5. **QR, deleted user** (stage 4): after "This account no longer exists.", the same code is not looked up again while it stays in view. The scanner remembers the last gone code and ignores it. Test `goneCodeIsNotLookedUpAgain`.
  6. **Dashboard map** (stage 4): when every marker sits at one point, the camera zooms to at most level 15 instead of fully in. The rule is a pure function `boundsZoomCap(points): Float?` that returns 15f when all points are equal. Test `samePointCapsZoom`.
- [ ] **Step 2: Run them.** Expected: each one FAILS.
- [ ] **Step 3: Implement each fix in the smallest change** that makes its test pass.
- [ ] **Step 4: Run all tests and build.** Run `./gradlew :composeApp:testDebugUnitTest :composeApp:assembleDebug`. Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 5: Commit.** `compose-app: stage 3-4 polish`
