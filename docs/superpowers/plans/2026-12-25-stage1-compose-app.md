# Stage 1 Compose App (foundation + shopping) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Compose Multiplatform Android app in `compose-app/` that is built the way the developer builds apps (ResturantKMP patterns) and covers onboarding, accounts, home, browsing, product page, favorites, cart, checkout, buyer orders, seller incoming orders and profile, against the stage 1 backend.

**Architecture:** Three modules copied in shape from `C:\Users\3pillars\StudioProjects\ResturantKMP`: `domain` (models, `RequestState`, repo interfaces, use cases), `data` (Ktor client, `XApiService`, `XRepoImpl`, `SettingsManager`, session handling) and `composeApp` (Voyager screens, `BaseViewModel`s, Koin `appModule`, theme). Call chain: `XApiService` → `XRepo`/`XRepoImpl` → `XUseCase` → `XViewModel` → `XScreen`. Glint adds polish in specific spots only.

**Tech Stack:** Kotlin 2.5.0, Compose Multiplatform 1.11.1 (pinned in Task 1: CMP 1.12+ needs AGP 9.1+), Android Gradle Plugin 8.13.2, Gradle 8.14.3, Voyager 1.1.0-beta03 (navigator, screenmodel, tab-navigator, bottom-sheet-navigator, transitions, koin), Koin 4.2.2, Ktor 3.6.3 (okhttp engine), kotlinx.serialization 1.13.0, multiplatform-settings 1.3.0, Coil 3.4.0 (+ coil-network-ktor3; 3.7 forces Compose 1.13), Glint 0.1.2 (`io.github.isllamm:glint`), Google Maps Compose + play-services-location (Android only).

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md` (section 8). **API contract:** `docs/superpowers/plans/2026-12-25-stage1-backend.md` (Tasks 3–8 define every endpoint and DTO used here).

## Global Constraints

- **Reproduce the developer's code, not generic patterns.** Before writing each kind of file, open the matching ResturantKMP file and follow it: `composeApp/.../BaseViewModel.kt`, `App.kt`, `core/di/AppModule.kt`, `core/session/*`, `ui/orders/list/*` (Screen/State/Event/ViewModel), `ui/orders/OrdersPaging.kt`, `data/.../HttpClientConnection.kt`, `SettingsManager.kt`, `SessionExpiry.kt`, `Constants.kt`, `remote/CartApiService.kt`, `remote/ApiErrors.kt`, `repo/CartRepoImpl.kt`, `domain/.../repo/CartRepo.kt`, `usecase/CartUseCase.kt`, `ApiBaseResponse.kt`, `RequestState.kt`, `StatusCode.kt`, `ServerMessage.kt`, and the tests in `composeApp/src/commonTest` (`orders/FakeRepos.kt`'s `TestScreenModels`). Copy the code patterns; **don't copy versions** (ResturantKMP is on Kotlin 2.1).
- Packages: `com.doubleclick.domain`, `com.doubleclick.data`, `com.doubleclick.marktinhome`. Android `applicationId` is `com.doubleclick.marktinhome.compose`, so it installs next to the old app; `namespace` is `com.doubleclick.marktinhome`.
- minSdk 23 (Glint), compileSdk 37 (okhttp 5 via Ktor needs it; `android.suppressUnsupportedCompileSdk=37`), targetSdk 36, JVM target 17. Install with `adb -s <device> install`, never `installDebug` (it installs on every connected device, including the owner's phone).
- Every API function has the shape `suspend fun x(args..., response: (RequestState<ApiBaseResponse<T>>) -> Unit)` and emits `RequestState.Loading` first. Paged lists use `ApiPagedResponse<T>` (defined in Task 2).
- ViewModels extend `BaseViewModel<State, Event>(initialState)`, are registered in Koin with `factory`, and are obtained in screens with Voyager's Koin helpers (`koinScreenModel` / `koinNavigatorScreenModel`, plus `parametersOf` when they take arguments). State is a plain data class (`isLoading`, `error`, `message`, data fields), not `RequestState`.
- Kotlin models mirror the backend DTOs field for field: `BigDecimal` → `Double`, ids → `Long`, timestamps → `String`. All `@Serializable` with defaults for every field.
- **API contract facts (from the backend's final review):**
  - The backend sends explicit JSON `null` for absent optional values (e.g. `imageUrl`, `phone`, `address`, `keywords`, `trademark`, `altPhone`, `latitude`, `longitude`, `decidedAt`, `myRating`). Declare those Kotlin fields nullable (`String? = null`, `Int? = null`, ...). Keep `coerceInputValues = true` in the JSON config as ResturantKMP does.
  - Timestamps are always `yyyy-MM-dd'T'HH:mm:ss.SSS'Z'` (UTC).
  - `PUT me` replaces the whole profile: always send the current name, phone, address and imageUrl together.
  - `POST uploads` accepts images only as jpeg/png/webp (≤ 10 MB). The image picker must re-encode other formats (e.g. HEIC) to JPEG before uploading.
  - Wrong HTTP methods and content types answer 405/415 in the error envelope (never 401). Only a real 401 means the session is dead.
- Images: an `imageUrl(raw: String?)` helper returns `raw` when it starts with `http`, otherwise `Constants.HOST.trimEnd('/') + raw`. The backend returns `/files/...` paths for uploads.
- Glint: every use is opted in module-wide with `dev.glint.compose.core.ExperimentalGlintApi`. Use it only in the places this plan names.
- All user-visible text lives in `composeApp/src/commonMain/composeResources/values/strings.xml`.
- Never touch the old `app/` module or the root build.

## Review Focus

1. **Server restarts or the token is revoked while the app is open:** the next call gets 401, and the app signs out once and returns to the start screen; it doesn't loop or stay stuck on a spinner. A wrong password on login must not trigger this. Test: Task 2 `sessionExpiryIgnoresLoginPath` and `sessionExpiryOnRevokedToken`.
2. **Tapping "Add to cart" or "Place order" twice quickly:** checkout sends one request; the button is disabled while it runs. Test: Task 7 `placeOrderIgnoresSecondTapWhileRunning`.
3. **No network or server down:** every screen shows an error with Retry instead of an endless spinner, and the error text is the generic localized message, not a raw exception. Test: Task 4 `homeShowsErrorAndRetries`.
4. **Validation messages from the server (422):** field errors show under the matching field (email taken, invalid reset code). Test: Task 3 `registerShowsEmailTakenUnderField`.
5. **Last page reached:** paged lists stop asking for more once `page == lastPage` and don't duplicate rows when a page loads twice. Test: Task 5 `productListStopsAtLastPageWithoutDuplicates`.

---

## File structure

```
compose-app/
├── settings.gradle.kts, build.gradle.kts, gradle.properties, gradlew(.bat), gradle/wrapper/*, gradle/libs.versions.toml
├── domain/src/commonMain/kotlin/com/doubleclick/domain/
│   ├── RequestState.kt, StatusCode.kt, ApiBaseResponse.kt, ApiPagedResponse.kt, ServerMessage.kt
│   ├── model/{auth,user,catalog,cart,order,upload}/...
│   ├── repo/{AuthRepo,UserRepo,CatalogRepo,CartRepo,OrderRepo,UploadRepo}.kt
│   └── usecase/{Auth,User,Catalog,Cart,Order,Upload}UseCase.kt
├── data/src/commonMain/kotlin/com/doubleclick/data/
│   ├── Constants.kt, HttpClientConnection.kt, SettingsManager.kt, SessionExpiry.kt, String.kt, ImageUrl.kt
│   ├── remote/{ApiUtil.kt, ApiErrors.kt, AuthApiService, UserApiService, CatalogApiService, CartApiService, OrderApiService, UploadApiService}.kt
│   └── repo/{Auth,User,Catalog,Cart,Order,Upload}RepoImpl.kt
└── composeApp/src/
    ├── commonMain/kotlin/com/doubleclick/marktinhome/
    │   ├── App.kt, BaseViewModel.kt, Platform.kt
    │   ├── core/di/AppModule.kt, core/session/{AppSession,SessionRouter}.kt, core/extension/*
    │   ├── theme/*, ui/components/*
    │   └── ui/{start,onboarding,auth,main,home,products,product,favorites,cart,checkout,orders,profile}/...
    ├── commonMain/composeResources/{values/strings.xml, drawable/*}
    ├── commonTest/kotlin/com/doubleclick/marktinhome/... (ViewModel tests with fake repos)
    └── androidMain/ (MainActivity, Platform.android.kt, location + map picker, AndroidManifest.xml, network_security_config.xml)
```

---

### Task 1: Project scaffold that builds, runs, and shows a Glint effect

**Files:**
- Create: everything under `compose-app/` for build setup: the wrapper (copy `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` from the repo root; properties → `gradle-8.14.3-bin.zip`), `settings.gradle.kts` (modules `:composeApp`, `:data`, `:domain`; repositories `google()`, `mavenCentral()`), `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `.gitignore`.
- Create: the three module `build.gradle.kts` files, modelled on ResturantKMP's (KMP with `androidTarget()` plus `iosX64/iosArm64/iosSimulatorArm64` declared but not built here; `data` and `domain` as `com.android.library` KMP modules), `composeApp/src/androidMain/{AndroidManifest.xml, kotlin/.../MainActivity.kt}`, and `composeApp/src/commonMain/kotlin/.../App.kt` with a temporary screen.

**Interfaces:**
- Produces: a building project. `App()` is the root composable called from `MainActivity.setContent`.

- [ ] **Step 1:** Write the version catalog with the exact versions in Tech Stack, plus kotlinx-coroutines (latest 1.x on Maven Central), kotlinx-datetime (latest), and test libs `kotlin-test` and `kotlinx-coroutines-test`. Add `optIn.add("dev.glint.compose.core.ExperimentalGlintApi")` to `composeApp`'s `kotlin { compilerOptions { } }`.
- [ ] **Step 2:** The temporary `App()` shows a full-screen `Box(Modifier.fillMaxSize().aurora())` with `TypewriterText("MarktInHome", style = TextStyle(color = Color.White, fontSize = 32.sp))` inside a Voyager `Navigator`, to prove Glint and Voyager both work.
- [ ] **Step 3: Run** `cd compose-app && ./gradlew :composeApp:assembleDebug`. Expected: BUILD SUCCESSFUL. **If Voyager 1.1.0-beta03 fails to compile or link against Compose Multiplatform 1.13** (spec risk): lower Compose Multiplatform one minor version at a time down to 1.11.x, which Glint is built against, and rebuild. If it still fails at 1.11, stop and report to the owner; don't switch navigation libraries.
- [ ] **Step 4: Run** it on the emulator (`emulator -avd BeautyE2E`, then `./gradlew :composeApp:installDebug` and `adb shell am start -n com.doubleclick.marktinhome.compose/com.doubleclick.marktinhome.MainActivity`). Take a screenshot. Expected: the aurora background with the typed title.
- [ ] **Step 5: Commit** `git add compose-app && git commit -m "compose-app: scaffold with Voyager and Glint"`

---

### Task 2: Core layer copied from ResturantKMP — RequestState, envelope, HTTP client, settings, session expiry, BaseViewModel, DI, theme

**Files:**
- Create (domain): `RequestState.kt`, `StatusCode.kt`, `ApiBaseResponse.kt`, `ServerMessage.kt` (copy from ResturantKMP and change the package), and `ApiPagedResponse.kt` (new).
- Create (data): `Constants.kt`, `HttpClientConnection.kt`, `SettingsManager.kt`, `SessionExpiry.kt`, `String.kt` (only `isNotNullOrEmptyString`, `toJson`, `fromJson`, `json()` and the error-key helpers; drop restaurant-specific ones), `ImageUrl.kt`, `remote/ApiUtil.kt` (the `get/post/put/deleteApiResponseSync` helpers from the version ResturantKMP uses), `remote/ApiErrors.kt`, and a multipart helper `postMultipartApiResponseSync`.
- Create (composeApp): `BaseViewModel.kt` (copy), `core/di/AppModule.kt` (shell + `initializeKoin()` as ResturantKMP does), `core/session/AppSession.kt` + `SessionRouter.kt` (adapted: signed in → `MainScreen`, otherwise → onboarding/login), `SessionExpiredHandler` as in ResturantKMP's App, `theme/` (AppTheme with Material 3 colors seeded from `#003C8F` primary and `#0077B6` secondary, light and dark), `ui/components/` (`LoadingView`, `ErrorView(message, onRetry)`, `EmptyView`, `AppTopBar`, `PrimaryButton` using Glint `pressScale`, `AsyncImage` wrapper calling `imageUrl()`, `MessageSnackbar`).
- Create (tests): `commonTest/.../TestScreenModels.kt` (copy from ResturantKMP `orders/FakeRepos.kt`), `commonTest/.../session/SessionExpiryTest.kt`, `commonTest/.../contract/ApiContractTest.kt`.

**Interfaces:**
- Produces:
  - `@Serializable data class ApiPagedResponse<T>(val status: String = "", val data: List<T> = emptyList(), val message: String = "", val meta: PageMeta = PageMeta())` and `@Serializable data class PageMeta(@SerialName("current_page") val currentPage: Int = 1, @SerialName("per_page") val perPage: Int = 20, val total: Int = 0, @SerialName("last_page") val lastPage: Int = 1)`.
  - `Constants`: `LOCAL_HOST = "http://10.0.2.2:8080/"` (emulator → PC; comment: on the phone use the PC's LAN IP), `HOST = LOCAL_HOST`, `BASE_URL = "${HOST}api/v1/"`, `TOKEN_KEY`, `USER_KEY`, `ONBOARDING_DONE_KEY`, `DEBUGMODE = true`.
  - `SettingsManager`: `saveToken(String)`, `getToken(): String`, `saveUser(User)`, `getUser(): User`, `setOnboardingDone()`, `isOnboardingDone(): Boolean`, `clearSession()`, plus the generic get/save functions from ResturantKMP.
  - `createHttpClient(settingsManager)`: ResturantKMP's client with `defaultRequest { url(Constants.BASE_URL) }`, so API services use relative paths like `"products"`, and its `HttpResponseValidator` → `SessionExpiry`. `SessionExpiry.AUTH_PATHS = listOf("auth/login", "auth/register", "auth/forgot-password", "auth/reset-password")`.
  - `createHttpClientSendFile(settingsManager)` for uploads.
  - `BaseViewModel<State, Event>(initialState)` with `state`, `currentState`, `updateState`, `stateOnStart`, `onEvent`.
- `composeApp/src/androidMain/res/xml/network_security_config.xml` allows cleartext to `10.0.2.2` and private LAN ranges in debug only; reference it from the debug manifest.

- [ ] **Step 1: Write failing tests.**
  - `SessionExpiryTest.sessionExpiryIgnoresLoginPath` (Review Focus 1): `isExpired(401, "http://10.0.2.2:8080/api/v1/auth/login", "Bearer t", "t")` → false.
  - `sessionExpiryOnRevokedToken`: `isExpired(401, ".../api/v1/me", "Bearer t", "t")` → true; the same with current token "other" → false; status 403 → false.
  - `ApiContractTest.decodesEnvelope`: decode `{"status":"success","data":{"id":1,"name":"A"},"message":""}` as `ApiBaseResponse<UserRef>` → `data.name == "A"`.
  - `decodesPagedMeta`: decode `{"status":"success","data":[{"id":1}],"message":"","meta":{"current_page":2,"per_page":20,"total":41,"last_page":3}}` → `meta.lastPage == 3`.
  - `validationErrorsReadable`: `errorDetails("""{"status":"error","data":{"errors":{"email":["This email is already registered."]}},"message":"x"}""").second["email"] == listOf("This email is already registered.")`.
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest`. Expected: FAIL (missing classes).
- [ ] **Step 3: Implement** by copying and adapting the listed ResturantKMP files.
- [ ] **Step 4: Run** the tests. Expected: PASS. Run `./gradlew :composeApp:assembleDebug`. Expected: success.
- [ ] **Step 5: Commit** `git commit -m "compose-app: core layer from ResturantKMP patterns"`

---

### Task 3: Start, onboarding and accounts (login, register, forgot/reset password)

**Files:**
- Create domain: `model/auth/{LoginRequest,RegisterRequest,ForgotPasswordRequest,ResetPasswordRequest,AuthResponse}.kt`, `model/user/{User,UserRef,UpdateMeRequest}.kt`, `repo/AuthRepo.kt`, `usecase/AuthUseCase.kt`.
- Create data: `remote/AuthApiService.kt`, `repo/AuthRepoImpl.kt`.
- Create composeApp: `ui/start/StartScreen.kt` (routes by session state), `ui/onboarding/{OnboardingScreen,OnboardingState,OnboardingEvent,OnboardingViewModel}.kt`, `ui/auth/login/*`, `ui/auth/register/*`, `ui/auth/forgot/*` (two steps: email, then code + new password); register in `AppModule`.
- Test: `commonTest/.../auth/{LoginViewModelTest,RegisterViewModelTest,ResetPasswordViewModelTest}.kt` with a `FakeAuthRepo`.

**Interfaces:**
- `AuthRepo`: `login(request: LoginRequest, response)`, `register(request: RegisterRequest, response)`, `logout(response)`, `forgotPassword(request: ForgotPasswordRequest, response)`, `resetPassword(request: ResetPasswordRequest, response)`. All return `ApiBaseResponse<AuthResponse>`, or `ApiBaseResponse<Unit?>` for logout/forgot/reset. Endpoints are in backend plan Task 3.
- `User(id: Long, name: String, email: String, phone: String = "", address: String = "", imageUrl: String = "", role: String = "USER")`.
- Login/Register ViewModels save the token and user through `SettingsManager`, and on success set `state.loggedIn = true` (the screen then replaces the navigator stack with `MainScreen`). A field error from a 422 goes into `state.fieldErrors: Map<String, String>`, shown under the field. Any other error goes into `state.message`. `state.failedAttempts` increments on every login failure.
- Onboarding: 4 pages with the old app's titles ("Easy To Handle", and the other three from `app/src/main/res/values/strings.xml`, fixing typos), `TypewriterText` titles on an `aurora` background, and the old illustrations copied from `app/src/main/res/drawable` into `composeResources/drawable`. The last page has Sign In / New User buttons. Finishing sets `onboardingDone`.
- Glint: the login and register header use `meshGradient()` (clipped); the login form is wrapped in `Modifier.shake(trigger = state.failedAttempts)`; buttons use `PrimaryButton` (pressScale).

- [ ] **Step 1: Write failing tests:**
  - `LoginViewModelTest.successSavesSession`: fake returns `Success(ApiBaseResponse(data = AuthResponse(accessToken = "tok", user = User(id = 1, name = "A"))))` → settings token `"tok"`, `state.loggedIn == true`.
  - `wrongPasswordShowsMessageAndShakes`: fake returns `Error("""{"status":"error","data":null,"message":"Email or password is incorrect."}""", StatusCode.Unauthorized)` → `state.message` is that text, `state.failedAttempts == 1`, `loggedIn == false`.
  - `RegisterViewModelTest.registerShowsEmailTakenUnderField` (Review Focus 4): a 422 body with `errors.email` → `state.fieldErrors["email"] == "This email is already registered."`.
  - `ResetPasswordViewModelTest.invalidCodeShowsUnderCodeField`; `successReturnsToLogin` (`state.done == true`).
  - Use a `MapSettings` (multiplatform-settings test implementation) for `SettingsManager`.
- [ ] **Step 2: Run** `./gradlew :composeApp:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement** the models, service, repo, use case, ViewModels, screens and Koin registrations.
- [ ] **Step 4: Run** the tests. Expected: PASS.
- [ ] **Step 5: Manual check** with the backend running (`cd backend && ./gradlew bootRun`). On the emulator: onboarding, then register a new user, which lands on the placeholder main screen; kill and relaunch the app and it goes straight to main; log in with a wrong password and the form shakes with the message; forgot password takes the code from the backend log.
- [ ] **Step 6: Commit** `git commit -m "compose-app: onboarding and accounts"`

---

### Task 4: Main shell and Home

**Files:**
- Create domain: `model/catalog/{ParentCategory,ChildCategory,Trademark,Ad,ProductSummary,ProductDetail,ColorOption,NamedRef,Home,HomeSection,Rating,Comment}.kt` (mirroring backend Task 5–6 DTOs), `repo/CatalogRepo.kt`, `usecase/CatalogUseCase.kt`.
- Create data: `remote/CatalogApiService.kt`, `repo/CatalogRepoImpl.kt`.
- Create composeApp: `ui/main/MainScreen.kt` (Voyager `TabNavigator` with tabs **Home, Cart, Groups, Profile**; Groups shows "Coming soon"; a drawer of parent categories), `ui/home/{HomeScreen,HomeState,HomeEvent,HomeViewModel}.kt`, `ui/home/components/*`.
- Test: `commonTest/.../home/HomeViewModelTest.kt` with `FakeCatalogRepo`.

**Interfaces:**
- `CatalogRepo` (all of it now, used by Tasks 4–6): `getHome`, `getCategories`, `getProducts(query: ProductQuery, page: Int, response: (RequestState<ApiPagedResponse<ProductSummary>>) -> Unit)`, `getProduct(id: String)`, `rate(productId: Long, stars: Int)`, `getComments(productId: Long, page: Int, response: (RequestState<ApiPagedResponse<Comment>>) -> Unit)`, `addComment(productId: Long, body: String)`, `getFavorites`, `addFavorite(productId: Long)`, `removeFavorite(productId: Long)`.
- `ProductQuery(query: String? = null, parentCategoryId: Long? = null, childCategoryId: Long? = null, trademarkId: Long? = null, sort: ProductSort = ProductSort.NEWEST)` with `enum class ProductSort(val apiValue: String) { NEWEST("newest"), TOP_DEALS("top_deals"), PRICE_ASC("price_asc"), PRICE_DESC("price_desc") }`.
- `HomeState(home: Home? = null, isLoading: Boolean = false, error: String = "")`; events `Retry`, `Refresh`.
- The Home screen has these sections, in this order: a search bar (`liquidGlass` over the ad slider using `rememberGlassState()` + `behindGlass`; tapping opens the search screen from Task 5), the ad slider (`HorizontalPager`, auto-advancing every 4 s), the parent category row, "Top deals" (horizontal, "See all" → Task 5 list with `TOP_DEALS`), recent searches as chips, the trademarks row, and one horizontal section per parent category. Loading uses Glint `AutoSkeleton(loading = state.isLoading) { HomeContent(state.home ?: Home.Sample) }` with a `Home.Sample` placeholder object. Errors use `ErrorView` with Retry.

- [ ] **Step 1: Write failing tests:**
  - `HomeViewModelTest.loadsHomeOnStart`: collecting `state` triggers one `getHome` call → `state.home` set, `isLoading == false`.
  - `homeShowsErrorAndRetries` (Review Focus 3): the fake returns `Error("Network error: timeout")` → `state.error` is the localized generic key (not the raw text) and `isLoading == false`; the `Retry` event calls `getHome` again; a success clears the error.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests. Expected: PASS. Manual: the emulator shows seeded home data with a skeleton while loading. Stop the backend, pull to refresh, see the error, start the backend, tap Retry, and data comes back.
- [ ] **Step 5: Commit** `git commit -m "compose-app: main shell and home"`

---

### Task 5: Product lists — search, category, trademark, top deals

**Files:**
- Create composeApp: `ui/products/{ProductListScreen,ProductListState,ProductListEvent,ProductListViewModel}.kt`, `ui/products/SearchScreen.kt` (text field + recent searches → opens the list with `query`), `ui/products/CategoryProductsScreen.kt` (parent category: a tab row of its children, each tab a `ProductListScreen` content with `childCategoryId`), `ui/components/ProductCard.kt`, `ui/components/Paging.kt` (copy `LoadMoreWhenNearEnd` and the footer pattern from ResturantKMP `OrdersPaging.kt`).
- Test: `commonTest/.../products/ProductListViewModelTest.kt`.

**Interfaces:**
- `ProductListScreen(query: ProductQuery, title: String)`; the ViewModel takes `ProductQuery` via `parametersOf`.
- State: `items: List<ProductSummary>`, `page`, `lastPage`, `total`, `isLoading`, `isLoadingMore`, `error`, `loadMoreError`, `sort`. Events: `LoadMore`, `Retry`, `Refresh`, `ChangeSort(ProductSort)`.
- A 2-column grid; a sort menu in the top bar; `AutoSkeleton` for the first page.

- [ ] **Step 1: Write failing tests:**
  - `productListStopsAtLastPageWithoutDuplicates` (Review Focus 5): the fake serves 2 pages (`lastPage = 2`) of 20 and 5 items; `LoadMore` twice, then a third time → exactly 25 unique items, and the fake received exactly 2 page requests (pages 1 and 2). Firing `LoadMore` twice before page 2 answers sends only one request.
  - `changeSortReloadsFromFirstPage`: after 2 pages, `ChangeSort(PRICE_ASC)` → the next request is page 1 with sort `price_asc`, and items are replaced, not appended.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests. Expected: PASS. Manual: search "shoe", open a category with child tabs, open top deals, and scroll to the end of a list.
- [ ] **Step 5: Commit** `git commit -m "compose-app: product lists and search"`

---

### Task 6: Product page, comments, favorites

**Files:**
- Create composeApp: `ui/product/{ProductScreen,ProductState,ProductEvent,ProductViewModel}.kt`, `ui/product/comments/{CommentsScreen,CommentsState,CommentsEvent,CommentsViewModel}.kt`, `ui/favorites/{FavoritesScreen,FavoritesState,FavoritesEvent,FavoritesViewModel}.kt`.
- Test: `commonTest/.../product/ProductViewModelTest.kt`.

**Interfaces:**
- `ProductScreen(productId: String)`, which accepts a numeric or legacy id (backend Task 5).
- The page shows: an image pager with dots, the name, price with the struck-through last price and a discount badge, the rating stars (tap to rate), the trademark, seller, color chips and size chips, a quantity stepper (1..99), the description rendered with `AnnotatedString.fromHtml(descriptionHtml)` in a `Text`, "Comments" → `CommentsScreen`, a favorite heart in the top bar with Glint `Modifier.pop(isFavorite)`, a share button (`shareUrl` through the platform share sheet; an `expect fun shareText(text: String)` with an Android `actual`), and a bottom "Add to cart" button. Adding to cart uses `CartUseCase.add` from Task 7; the snackbar says "Added to cart". When the product has colors or sizes, the button stays disabled until one of each is chosen.
- Favorite toggling is optimistic: flip it in state at once and roll back with a message on error.
- Rating: `rate(stars)` updates `avgRating`, `ratingCount` and `myRating` from the response. A 403 (own product) shows the server message.

- [ ] **Step 1: Write failing tests:**
  - `favoriteToggleIsOptimisticAndRollsBack`: the fake's `addFavorite` returns an error → state goes `isFavorite` true, then back to false, and `message` is set.
  - `addToCartNeedsColorAndSizeWhenOffered`: a product with colors ["Red"] and sizes ["M"] → `canAddToCart == false` until both are selected.
  - `ratingUpdatesFromResponse`.
- [ ] **Step 2: Run.** Expected: FAIL. (Task 7's `CartRepo` interface is needed; create the interface here with `add` only, and Task 7 completes it.)
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests. Expected: PASS. Manual: open a product, pick a color and size, favorite it (it pops), rate it, add a comment, and see it in Favorites from Profile (Task 9 adds the entry; until then open it from a temporary button and remove that button in Task 9).
- [ ] **Step 5: Commit** `git commit -m "compose-app: product page, comments, favorites"`

---

### Task 7: Cart and checkout

**Files:**
- Create domain: `model/cart/{Cart,CartItem,AddToCartRequest,UpdateCartRequest}.kt`, `model/order/{CheckoutRequest,Order,OrderItem}.kt`; complete `repo/CartRepo.kt` and add `repo/OrderRepo.kt` (with `checkout` now; Task 8 adds the rest), plus their use cases.
- Create data: `remote/CartApiService.kt`, `remote/OrderApiService.kt`, the repo impls.
- Create composeApp: `ui/cart/{CartScreen,CartState,CartEvent,CartViewModel}.kt` (the Cart tab), `ui/checkout/{CheckoutScreen,CheckoutState,CheckoutEvent,CheckoutViewModel}.kt`, `ui/checkout/LocationPicker.kt` (`expect` composable) + `androidMain` `actual` using Google Maps Compose and the fused location provider.
- Modify: `composeApp/src/androidMain/AndroidManifest.xml` (location permissions + `com.google.android.geo.API_KEY` meta-data). Take the key value from the old app's `app/src/main/res/values/google_maps_api.xml` (`google_maps_key`) and put it in `composeApp/src/androidMain/res/values/maps.xml`.
- Test: `commonTest/.../cart/CartViewModelTest.kt`, `commonTest/.../checkout/CheckoutViewModelTest.kt`.

**Interfaces:**
- `CartRepo`: `getCart`, `add(request: AddToCartRequest)`, `update(itemId: Long, quantity: Int)`, `remove(itemId: Long)`. Every call returns `ApiBaseResponse<Cart>`; the ViewModel always replaces its cart with the returned one.
- `OrderRepo.checkout(request: CheckoutRequest, response: (RequestState<ApiBaseResponse<List<Order>>>) -> Unit)`.
- The Cart screen has item rows (image, name, color/size, a quantity stepper, swipe or icon to remove), the total shown with Glint `RollingNumber(state.cart.total, format = { formatMoney(it) })`, and "Checkout" → `CheckoutScreen`. The empty state has a button back to Home. The quantity stepper sends each change. While an update runs, that row's controls are disabled.
- The Checkout form has recipient name (prefilled from the user), phone (prefilled), alt phone, address (prefilled), and a location picker ("Use my location" plus a draggable map pin; optional). "Place order" is disabled while `isPlacing`. On success: Glint confetti (`rememberConfettiState()` + `Modifier.confetti` on the screen root, `celebrate()`), then the "Order placed" view with a "View my orders" button (Task 8). Field errors from a 422 show under the fields; "Your cart is empty." shows as a message.

- [ ] **Step 1: Write failing tests:**
  - `CartViewModelTest.quantityChangeReplacesCartFromResponse`.
  - `removingLastItemShowsEmptyState`.
  - `CheckoutViewModelTest.placeOrderIgnoresSecondTapWhileRunning` (Review Focus 2): the fake's checkout waits on a `CompletableDeferred`; send `PlaceOrder` twice → exactly 1 checkout call; complete it → `state.placedOrders.size` matches the response and `isPlacing == false`.
  - `checkoutFieldErrorsShowUnderFields`: a 422 with `errors.phone` → `fieldErrors["phone"]` set.
  - `prefillsFromSavedUser`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests. Expected: PASS. Manual: add 2 products from different sellers, change quantities (the total rolls), check out with "Use my location" on the emulator (set a location through the emulator controls), see the confetti, and the cart is empty afterwards.
- [ ] **Step 5: Commit** `git commit -m "compose-app: cart and checkout"`

---

### Task 8: My orders and seller incoming orders

**Files:**
- Modify: `repo/OrderRepo.kt`, `OrderUseCase`, `OrderApiService`, `OrderRepoImpl`.
- Create composeApp: `ui/orders/{OrderCard,OrderStatusUi}.kt`, `ui/orders/mine/{MyOrdersScreen,MyOrdersState,MyOrdersEvent,MyOrdersViewModel}.kt`, `ui/orders/incoming/{IncomingOrdersScreen,IncomingOrdersState,IncomingOrdersEvent,IncomingOrdersViewModel}.kt`, `ui/orders/details/OrderDetailsScreen.kt` (read-only; for the seller, Accept/Cancel buttons plus a map pin when a location is present).
- Test: `commonTest/.../orders/{MyOrdersViewModelTest,IncomingOrdersViewModelTest}.kt`.

**Interfaces:**
- `OrderRepo`: `getMyOrders(page)`, `getIncoming(status: OrderStatus?, page)` → `ApiPagedResponse<Order>`; `accept(orderId: Long)`, `cancel(orderId: Long)` → `ApiBaseResponse<Order>`.
- `enum class OrderStatus { PENDING, ACCEPTED, CANCELLED }`.
- Incoming has a status filter (chips: Pending default / Accepted / Cancelled / All) and paging (Task 5 helpers). Accept/Cancel ask for confirmation (a Material dialog, not a browser alert), then replace the order in the list. On a 409, show "This order was already handled." and reload the list. Order totals use `RollingNumber`.

- [ ] **Step 1: Write failing tests:**
  - `IncomingOrdersViewModelTest.acceptReplacesOrderInList`: under the "All" filter the accepted order stays with status ACCEPTED; under "Pending" it is removed.
  - `conflictReloadsList`: accept returns `Error(..., StatusCode.Conflict)` → `message == "This order was already handled."` and the page-1 reload is requested.
  - `MyOrdersViewModelTest.pagesUntilLastPage`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests. Expected: PASS. Manual: as buyer, see the order from Task 7 as Pending; log in as `seller@marktinhome.local` / `password123`, accept it under Incoming; as buyer again it shows Accepted.
- [ ] **Step 5: Commit** `git commit -m "compose-app: buyer and seller orders"`

---

### Task 9: Profile, avatar upload, logout, and end-to-end run on the phone

**Files:**
- Create domain/data: `model/upload/Upload.kt`, `repo/{UserRepo,UploadRepo}.kt` + use cases, `remote/{UserApiService,UploadApiService}.kt` (multipart part `file` via `createHttpClientSendFile`), repo impls.
- Create composeApp: `ui/profile/{ProfileScreen,ProfileState,ProfileEvent,ProfileViewModel}.kt` (the Profile tab), `ui/profile/edit/{EditProfileScreen,...}.kt`, an `expect` image picker with an Android `actual` (`ActivityResultContracts.PickVisualMedia`) returning bytes, name and MIME type.
- Test: `commonTest/.../profile/ProfileViewModelTest.kt`.

**Interfaces:**
- `UserRepo`: `getMe`, `updateMe(UpdateMeRequest)` → `ApiBaseResponse<User>`. `UploadRepo.upload(bytes: ByteArray, fileName: String, mimeType: String)` → `ApiBaseResponse<Upload>`.
- Profile shows the avatar, name, email and phone, plus rows: Edit profile, My orders, Incoming orders (shown for everyone, since any user can sell), Favorites, Logout. Remove the temporary Favorites button from Task 6. Changing the avatar uploads, then calls `updateMe` with the current name/phone/address plus `imageUrl = upload.url` (PUT replaces the whole profile). Logout calls `auth/logout`, then (even on failure) clears the session and restarts at Start, using ResturantKMP's `LocalRestartApp` pattern.

- [ ] **Step 1: Write failing tests:**
  - `ProfileViewModelTest.avatarUploadThenUpdatesMe`: the upload fake returns `url = "/files/2026/12/a.png"` → `updateMe` is called with that `imageUrl`, and the state user image is updated.
  - `logoutClearsSessionEvenIfServerFails`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** all tests: `./gradlew :composeApp:testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: End-to-end on the phone.** Set `Constants.HOST` to the PC's LAN IP (`ipconfig` → IPv4), start the backend, and install with `./gradlew :composeApp:installDebug` (device `R5CX73Y3DLV`; if the install is refused with a verification error, approve the prompt on the phone and retry). Walk through: register → browse → product → add to cart → checkout → seller accepts (second account) → buyer sees Accepted → change avatar → logout. Expected: no crash (`adb logcat -b crash` empty) and screenshots of each step.
- [ ] **Step 6:** Set `Constants.HOST` back to `LOCAL_HOST` (the emulator address) and **commit** `git commit -m "compose-app: profile, uploads, logout"`
