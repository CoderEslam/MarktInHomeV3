# Stage 4 Compose App (selling, admin, dashboard, QR) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add these to the app:
- **Selling:** "My products", and a product editor with photos, colors, sizes, keywords and a formatted description.
- **Admin screens:** categories, sub-categories, trademarks and ads.
- **Seller dashboard:** charts, totals and a map of where buyers are.
- **QR codes:** show my QR code, and scan one.

**Architecture:** The same layers as stages 1–3, in the developer's own style: `XApiService` → `XRepo`/`XRepoImpl` → `XUseCase` → `BaseViewModel` → Screen. Every new entry point hangs off the Profile screen, plus Edit and Delete on my own product's page. Charts are drawn with Compose `Canvas`, with no chart library. QR codes are drawn with qrose. Scanning is CameraX + ML Kit behind `expect`/`actual`.

**Tech Stack:** unchanged from stage 3 (Kotlin 2.5.0, Compose Multiplatform 1.11.1, Voyager, Koin, Ktor 3.6.3, Coil 3.4.0, Glint 0.1.2, maps-compose 6.12.2). New libraries, with versions pinned so they don't force Compose 1.12 (checked on Maven Central on 2026-12-26):
- `com.mohamedrejeb.richeditor:richeditor-compose:1.1.0` (commonMain). It is the newest release built on Compose 1.11.1; 1.2.0 and later need 1.12.
- `io.github.alexzhirkevich:qrose:1.1.2` (commonMain). It is built on Compose 1.10; 1.2.0 and later need 1.12.
- `androidx.camera:camera-camera2`, `camera-lifecycle` and `camera-view` at 1.7.0 (androidMain). If AGP 8.13.2 rejects 1.7.0, use 1.6.2 and note it in the report.
- `com.google.mlkit:barcode-scanning:17.3.0` (androidMain). It is the bundled model, so it works with no Play-services download.

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md`, sections 8.3, 8.4 and 9 (stage 4).
- **API contract:** `docs/superpowers/plans/2026-12-26-stage4-backend.md`, for every new endpoint and DTO. Stage 1 supplies `ProductDetail`, the categories, trademarks, ads and `GET users/{id}`.
- **Earlier rulings:** `docs/superpowers/stage{1,2,3}-followups.md`.

## Global Constraints

- **eslam-skill binds every task.** Before writing each kind of file, open the closest existing file in `compose-app/` and reproduce its pattern. The stage 3 `PostEditorViewModel` is the template for the product editor, and the stage 1 `IncomingOrders` and `Favorites` screens are the templates for lists. ResturantKMP is the reference behind those.
  - The call chain is `XApiService` → `XRepo`/`XRepoImpl` → `XUseCase` → `BaseViewModel<State, Event>` → Screen.
  - API functions have the shape `suspend fun x(..., response: (RequestState<...>) -> Unit)`, emitting `Loading` first.
  - Each screen has its own `XScreen`/`XState`/`XEvent`/`XViewModel` files.
  - ViewModels are Koin `factory` entries in `appModule`. Use `parametersOf` for arguments.
  - No new architecture: no new Result or error types, and no new navigation.
- **Compose Multiplatform:** shared code goes in `commonMain`. Platform features go behind `expect`/`actual`, with an Android actual and an iOS stub. Only Android is built.
- **Rules carried from stages 2–3 (all binding):**
  - **Screens:** every new Voyager screen holds only Serializable params plus `override val key: ScreenKey = uniqueScreenKey`, and is added to `ScreenSerializationTest`.
  - **Dates and money:** dates are shown through `formatLocalDateTime`, and money through the existing price formatter.
  - **Pickers:** they guard `ActivityNotFoundException`. Photos use the existing `rememberImagesPicker` / `rememberImagePicker`, which trim to the limit before encoding.
  - **Network writes:**
    - a write the user started runs its network part in `withContext(NonCancellable)`;
    - the in-flight flag is set before `launch`, so a double tap sends one request.
  - **Errors and text:**
    - errors are shown only through `getErrorMessage` / `toErrorDisplay`, and a 422 maps onto the form's fields;
    - every string goes in `strings.xml`;
    - icons are Feather icons through `AppIcons`;
    - touch targets are ≥ 48dp, with a `contentDescription` on every icon-only button.
  - **Global update flows:** they use `MutableSharedFlow(extraBufferCapacity = 16, onBufferOverflow = DROP_OLDEST)`.
  - **Tests:** they use `TestScreenModels.tearDown()` and the `@BeforeTest` subscriber-count guard for any test that listens to a global flow.
  - **Editors:** an editor with a draft asks "Discard changes?" on Back, using `SystemBackHandler`.
- **Roles:** `User.isAdmin` is `role == "ADMIN"`. Admin rows show only for admins, and the server is still the authority: a 403 shows its message.
- **Selling:** any signed-in user can sell, so "My products" and "Sales dashboard" show for everyone.
- **QR content:** `marktinhome://user/{id}`, the same scheme as the stage 1–3 share links.
  - On scan:
    - `user/{id}` → `GET users/{id}`, then open the chat with that user. A 404 shows "This account no longer exists.". My own code shows "This is your own code.".
    - `group/{id}` → open the group.
    - `product/{id}` → open the product.
    - Anything else, including the old app's `<uid>/chat` codes, shows "This QR code isn't from MarktInHome.".
- **Glint (spec 8.3), only in these places:**
  - `AutoSkeleton` on the first load of "My products" and of the dashboard;
  - `RollingNumber` for the dashboard's total and year sales;
  - `pressScale` on the editor's Save button.
- **Process:**
  - never run two Gradle builds at once, and never run `./gradlew --stop`;
  - install with `adb -s emulator-5554 install -r`, never `installDebug`;
  - the owner's phones (`9ec70f68`, `R5CX73Y3DLV`) are never touched by an implementer;
  - **the camera, photo picker and microphone are never opened on them**;
  - before every emulator tap, check that the foreground package is `com.doubleclick.marktinhome`. Another app shares the emulator. If it isn't, stop and report.
  - Manual checks use the emulator and the dev accounts `seller@marktinhome.local` and `admin@marktinhome.local` (password `password123`) against the controller's backend on port 8080. Never stop or restart that backend.

## Review Focus

1. **Saving a product when a photo upload fails halfway, or tapping Save twice:** nothing is saved until every photo is uploaded, Retry doesn't upload finished photos again, and one product is created. Tests: Task 2 `failedUploadKeepsTheFormAndRetryResumes`, `saveSendsOnce`.
2. **Editing a product starts from what it has:** photos, colors, sizes, keywords and the description come back exactly. Saving with nothing changed doesn't ask "Discard changes?". The description round-trips through HTML without losing bold or lists. Tests: Task 2 `editStartsFromTheProduct`, `untouchedEditHasNoDraft`, `descriptionHtmlRoundTrips`.
3. **A product deleted on one screen disappears from the others:** it leaves "My products" once, and its open page shows "This product is no longer for sale.". Tests: Task 2 `deletedProductLeavesMyProducts`, `openProductPageReactsToDelete`.
4. **Deleting a category that still has products:** the 409 message shows, and the row stays. A non-admin who reaches an admin screen through a stale role sees the 403 message, not a crash. Tests: Task 3 `categoryInUseShowsServerMessage`, `forbiddenShowsServerMessage`.
5. **Scanning a code that isn't ours, a deleted user or my own code:** a clear message each time, never a crash and never a blank screen. The same code read 30 times a second by the camera opens one screen. Tests: Task 5 `qrRouting`, `scannerOpensOnce`.

---

## File structure

```
compose-app/
├── domain/src/commonMain/kotlin/com/doubleclick/domain/
│   ├── model/catalog/{ProductRequest,ColorRequest,MyProduct,CategoryRequest,ChildCategoryRequest,TrademarkRequest,AdRequest}.kt
│   ├── model/dashboard/{Dashboard,MonthStat,DayStat,OrderLocation}.kt
│   ├── model/user/User.kt (+ isAdmin)
│   ├── repo/{SellerRepo,AdminCatalogRepo,DashboardRepo}.kt
│   └── usecase/{SellerUseCase,MyProductsPager,AdminCatalogUseCase,DashboardUseCase}.kt
├── data/src/commonMain/kotlin/com/doubleclick/data/
│   ├── remote/{SellerApiService,AdminCatalogApiService,DashboardApiService}.kt
│   └── repo/{SellerRepoImpl,AdminCatalogRepoImpl,DashboardRepoImpl}.kt
└── composeApp/src/
    ├── commonMain/.../core/qr/{QrScanner.kt (expect), QrRouter.kt}
    ├── androidMain/.../core/qr/QrScanner.android.kt, iosMain stub
    ├── commonMain/.../ui/user/screens/selling/
    │   ├── ProductUpdates.kt
    │   ├── mine/{MyProductsScreen,MyProductsState,MyProductsEvent,MyProductsViewModel}.kt
    │   ├── editor/{ProductEditorScreen,ProductEditorState,ProductEditorEvent,ProductEditorViewModel}.kt
    │   └── components/{EditorPhotos,ColorsField,ChipsField,CategoryPicker,DescriptionEditor}.kt
    ├── commonMain/.../ui/user/screens/admin/
    │   ├── categories/AdminCategories*.kt, trademarks/AdminTrademarks*.kt, ads/AdminAds*.kt
    │   └── form/{AdminItemFormScreen,AdminItemFormState,AdminItemFormEvent,AdminItemFormViewModel}.kt
    ├── commonMain/.../ui/user/screens/dashboard/{DashboardScreen,DashboardState,DashboardEvent,DashboardViewModel}.kt, components/{BarChart,SalesMap}.kt
    ├── commonMain/.../ui/user/screens/qr/{MyQrScreen.kt, scan/{ScanQrScreen,ScanQrState,ScanQrEvent,ScanQrViewModel}.kt}
    └── commonTest/.../{selling,admin,dashboard,qr}/*
```

---

### Task 1: Data layer for selling, admin and the dashboard

**Files:** the domain and data files above, plus `ProductUpdates.kt`. Modify `Constants.kt`, `AppModule.kt` and `User.kt`. Tests go in `commonTest/.../selling/SellerContractTest.kt`, `admin/AdminContractTest.kt` and `dashboard/DashboardContractTest.kt`, in the style of `groups/GroupContractTest.kt`.

**Interfaces:**
- **Models** mirror the backend DTOs field for field (backend Tasks 1–3). `price`, `lastPrice`, `discount` and `sales` use the same Kotlin type as the existing `ProductDetail.price`.
- **`SellerApiService`:**
  - `createProduct(ProductRequest)` and `updateProduct(id, ProductRequest)` both return `ProductDetail`;
  - `deleteProduct(id)` returns `Unit?`;
  - `getMyProducts(page, perPage)` is a paged `MyProduct`, parsed like the existing paged lists.
- **`AdminCatalogApiService`:**
  - create, update and delete for `admin/categories`, `admin/child-categories`, `admin/trademarks` and `admin/ads`;
  - the reads reuse `CatalogUseCase.getCategories` / `getTrademarks` / `getAds` (add `getAds` if it is missing).
- **`DashboardApiService.getDashboard(year: Int?, month: Int?, tz: String)`** returns `Dashboard`. The ViewModel passes `TimeZone.currentSystemDefault().id`.
- **`ProductUpdates`** is a global object with `events: SharedFlow<ProductChange>`. `ProductChange` is `Saved(product: ProductDetail, isNew: Boolean)` or `Deleted(id: Long)`. The buffer follows the Global Constraints.
- `val User.isAdmin: Boolean get() = role == "ADMIN"`.

- [ ] **Step 1: Write failing contract tests** with Ktor `MockEngine`, as the stage 3 contract tests do:
  - `createProductPostsTheRequestBody`: the path is `products`, the method POST, and the JSON has `images`, `colors[0].hex`, `childCategoryId`, and `trademarkId: null`;
  - `myProductsParsesMeta`;
  - `deleteProductIsDelete`;
  - `adminPathsAndMethods`: one check per endpoint;
  - `dashboardSendsTzAndParses`: the query has `tz=Africa%2FCairo`, and 12 `months` are parsed;
  - `forbiddenIs403State`: a 403 envelope reaches the callback as an error with the server message;
  - `userIsAdmin`.
- [ ] **Step 2: Run** `cd compose-app && ./gradlew :composeApp:testDebugUnitTest --tests '*ContractTest*'`. Expected: FAIL.
- [ ] **Step 3: Implement**, and register the API services, repos and use cases as `single` in `appModule`.
- [ ] **Step 4: Run** `./gradlew :composeApp:testDebugUnitTest`. Expected: all pass (403 before this plan, plus the new tests).
- [ ] **Step 5: Commit** `git commit -m "compose-app: stage 4 data layer (selling, admin catalog, dashboard)"`

---

### Task 2: My products and the product editor

**Files:** `selling/mine/*`, `selling/editor/*`, `selling/components/*`. Modify:
- `ProfileScreen` (a "My products" row);
- `ProductScreen` and `ProductViewModel` (Edit and Delete in the top bar when `product.seller.id == me`; react to `ProductUpdates`);
- `UserNavigation.kt` (`openMyProducts()`, `openProductEditor(productJson: String?)`);
- `AppModule.kt`, `libs.versions.toml` (richeditor), `strings.xml`, `ScreenSerializationTest`.

Tests: `selling/{ProductEditorViewModelTest,MyProductsViewModelTest}.kt`, and additions to `product/ProductViewModelTest.kt`.

**Behaviour:**
- **My products** is a paged list using the existing `Pager`: a photo, the name, the price with the old price struck through when discounted, and an "Updated …" date.
  - Tapping a row opens the product page.
  - Each row's menu has Edit and Delete. Delete asks "Delete this product? It will no longer be for sale." first.
  - A "+" FAB opens an empty editor.
  - The first load shows `AutoSkeleton`, and an empty list shows `EmptyView` with "You aren't selling anything yet.".
  - It listens to `ProductUpdates`: `Saved(isNew = true)` adds the product at the top once, `Saved(isNew = false)` updates its row in place, and `Deleted` removes it.
- **Editor state** follows `PostEditorState`:
  - `photos: List<EditorMedia>`, with up to 10 photos and no video;
  - `name`, `price`, `lastPrice` (as typed text);
  - `condition` (`NEW` by default);
  - `parentCategoryId`, `childCategoryId`, `trademarkId`;
  - `colors: List<ColorOption>`, `sizes: List<String>`, `keywords: List<String>`;
  - `descriptionHtml`;
  - `isSaving`, `fieldErrors`, `message`, `savedProductId`;
  - the originals, for `hasDraft`.
- **Editor fields:**
  - **Photos:** a horizontal row with add (`rememberImagesPicker(maxCount = photosLeft)`), remove, and "Move left" to reorder. The first photo is the cover.
  - **Price fields:** decimal keyboards. A client check gives "Enter a price." before sending. Everything else is left to the server's 422.
  - **Category:** two dropdowns. The parent's choice filters the sub-categories. They are loaded with `getCategories` when the editor opens; a failure there shows `ErrorView` with Retry.
  - **Trademark:** an optional dropdown with "None".
  - **Colors:** chips. "Add color" opens a small dialog with a name and a choice from 12 preset swatches, or "No swatch" (hex null).
  - **Sizes and keywords:** chips with a text field and Add. Empty and duplicate entries are ignored, compared case-insensitively. Keywords are sent joined with `,`.
  - **Description:** `DescriptionEditor` wraps richeditor's `RichTextState` with a toolbar for bold, italic, underline, strikethrough, bullet list and numbered list. It loads with `setHtml(product.descriptionHtml)` and saves with `toHtml()`. An empty editor is sent as `null`.
- **Save** is the `PostEditor` flow:
  - the in-flight flag is set first;
  - each local photo is uploaded inside `withContext(NonCancellable)` and swapped to a remote one;
  - a failure stops with everything kept;
  - then create or update is called;
  - a 422 maps onto the fields;
  - success publishes `ProductUpdates.Saved` and closes the editor.
- **Editing an existing product:** the product page passes `json().encodeToString(product)`. A 404 on save shows "This product is no longer for sale." and closes the editor.
- **Product page for my product:** Edit opens the editor, and Delete asks, then deletes and publishes `Deleted`. Any open `ProductScreen` for that id that receives `Deleted` shows the message and goes back. It ignores deletes for other ids. `Saved` for its id replaces the shown product.

- [ ] **Step 1: Write failing tests.**
  - **`ProductEditorViewModelTest`:**
    - `newProductNeedsPhotoNameCategoryAndPrice`: the client checks, with no request sent;
    - `failedUploadKeepsTheFormAndRetryResumes` (Review Focus 1): photo 2 of 3 fails → the form is unchanged, photo 1 is now remote, and Retry uploads only photos 2 and 3;
    - `saveSendsOnce` (Review Focus 1): two Save events → one create;
    - `serverFieldErrorsShowOnFields`: a 422 on `childCategoryId` and `price`;
    - `editStartsFromTheProduct` (Review Focus 2);
    - `untouchedEditHasNoDraft` (Review Focus 2);
    - `descriptionHtmlRoundTrips` (Review Focus 2): `<p><b>Hi</b></p><ul><li>a</li></ul>` → load → save sends HTML that still has `<b>`, `<ul>` and `<li>`. If richeditor's state can't run in a common unit test, test the ViewModel with a fake description holder and say so in the report;
    - `duplicateSizesAndKeywordsIgnored`;
    - `savePublishesProductUpdates`;
    - `editOfDeletedProductShowsMessage`.
  - **`MyProductsViewModelTest`:**
    - `firstPageThenNext`;
    - `newSavedProductAppearsOnceAtTop`;
    - `deletedProductLeavesMyProducts` (Review Focus 3);
    - `deleteFailureKeepsRowWithMessage`.
  - **`ProductViewModelTest`:**
    - `openProductPageReactsToDelete` (Review Focus 3);
    - `deleteFromProductPagePublishes`;
    - `editAndDeleteOnlyForMyProduct`.
- [ ] **Step 2: Run** the new tests. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :composeApp:testDebugUnitTest` and `./gradlew :composeApp:assembleDebug`. Expected: all pass, and the APK builds.
- [ ] **Step 5: Emulator check**, signed in as `seller@marktinhome.local`:
  - create a product with 2 photos (the emulator's own sample images only), a color, sizes and a bold description;
  - it appears in "My products" and on its page;
  - edit the price, then the discount shows;
  - delete it, then it leaves the list.
  - Report what you saw.
- [ ] **Step 6: Commit** `git commit -m "compose-app: my products and product editor"`

---

### Task 3: Admin screens

**Files:** `admin/**`. Modify:
- `ProfileScreen`: an "Admin" section with "Categories", "Trademarks" and "Ads", only when `user.isAdmin`;
- `UserNavigation.kt`, `AppModule.kt`, `strings.xml`, `ScreenSerializationTest`.

Tests go in `admin/*ViewModelTest.kt`.

**Behaviour:**
- **`AdminCategoriesScreen`:**
  - parent categories in `sortOrder`, each expandable to its sub-categories;
  - a parent's menu has Edit, Delete and "Add sub-category", and a sub-category's menu has Edit and Delete;
  - a FAB adds a parent.
- **`AdminTrademarksScreen` and `AdminAdsScreen`** are lists with a FAB, and Edit and Delete in each row's menu. An ad row shows its image and text.
- **`AdminItemFormScreen(kind: String /* CATEGORY | CHILD | TRADEMARK | AD */, itemJson: String?, parentId: Long?)`** is one form screen. Its fields depend on the kind:
  - CATEGORY: name, image, sort order;
  - CHILD: name, image, and a parent dropdown;
  - TRADEMARK: name and image;
  - AD: text and a required image.
- **Form save** follows the `EditGroup` flow: upload the image if a new one was picked (inside `NonCancellable`), then save. A 422 or 409 shows on the field or as a message. Success returns to the list, which reloads.
- **Deletes ask first.** A 409 or 403 shows the server's message, and the row stays.

- [ ] **Step 1: Write failing tests:**
  - `categoriesLoadWithChildren`;
  - `categoryInUseShowsServerMessage` (Review Focus 4);
  - `forbiddenShowsServerMessage` (Review Focus 4);
  - `formUploadsImageThenSaves`;
  - `duplicateTrademarkShowsOnName`: a 409 shows its message;
  - `childFormNeedsParent`;
  - `adNeedsImage`;
  - `adminRowsOnlyForAdmins`: in the Profile ViewModel state.
- [ ] **Step 2–4:** Run the tests (FAIL), implement, then run all the tests and `assembleDebug` (PASS).
- [ ] **Step 5: Emulator check** as `admin@marktinhome.local`:
  - add the category "Toys" with a sub-category "Lego";
  - rename a trademark;
  - add an ad;
  - try to delete "Electronics", then the 409 message shows;
  - as `seller@…`, the Admin section isn't shown.
- [ ] **Step 6: Commit** `git commit -m "compose-app: admin catalog screens"`

---

### Task 4: Seller dashboard

**Files:** `dashboard/**`. Modify `ProfileScreen` (a "Sales dashboard" row), `UserNavigation.kt`, `AppModule.kt`, `strings.xml` and `ScreenSerializationTest`. Tests go in `dashboard/DashboardViewModelTest.kt`.

**Behaviour** (it matches the old app: orders per month, orders per day of a month, total sales, and a buyer map):
- **Top:**
  - `RollingNumber` cards for "Total sales", and for the year's sales and orders;
  - a year dropdown from `dashboard.years`.
- **"Orders by month":**
  - a 12-bar `BarChart` (Canvas, with month labels from the existing date strings);
  - a toggle between Orders and Sales;
  - tapping a bar selects that month.
- **"Orders by day":** the chosen month's days as a bar chart, with the same toggle.
- **"Where your buyers are":** maps-compose `GoogleMap` with one marker per location (the title is the address). The camera fits all markers, or shows Cairo when there are none, with the note "No orders with a location yet.".
- **Loading and errors:**
  - Changing the year or month reloads with `getDashboard(year, month, tz)`.
  - The first load shows `AutoSkeleton`, and later loads keep the old data with a thin progress bar.
  - An error shows `ErrorView` with Retry on the first load, and a snackbar later.
  - A late answer for an old year or month is ignored, using a generation counter.
- **`BarChart(values: List<Float>, labels: List<String>, selected: Int?, onSelect: (Int) -> Unit)`:**
  - every value 0 draws flat bars, with no divide-by-zero;
  - each bar has a semantics `contentDescription` such as "March: 12 orders";
  - each bar is tappable with a ≥ 48dp touch target.

- [ ] **Step 1: Write failing tests:**
  - `loadsCurrentYearWithDeviceTz`;
  - `changingMonthReloadsAndIgnoresLateOldAnswer`;
  - `errorThenRetry`;
  - `emptyDashboardShowsZeros`;
  - `toggleSwitchesOrdersAndSales`.
- [ ] **Step 2–4:** Run the tests (FAIL), implement, then run all the tests and `assembleDebug` (PASS).
- [ ] **Step 5: Emulator check** as `seller@…`, using the dev sales data from backend Task 3: the bars, the totals and the markers around Cairo show; change the year and the month.
- [ ] **Step 6: Commit** `git commit -m "compose-app: seller dashboard"`

---

### Task 5: My QR code and scanning

**Files:** `qr/**`, `core/qr/*` (an expect in commonMain, an actual in androidMain, a stub in iosMain). Modify:
- `ProfileScreen` (the "My QR code" and "Scan a QR code" rows);
- `AndroidManifest.xml` (`<uses-permission android:name="android.permission.CAMERA"/>` and `<uses-feature android:name="android.hardware.camera" android:required="false"/>`);
- `libs.versions.toml` (qrose, camerax, mlkit), `UserNavigation.kt`, `AppModule.kt`, `strings.xml`, `ScreenSerializationTest`.

Tests go in `qr/{QrRouterTest,ScanQrViewModelTest}.kt`.

**Interfaces:**
- `sealed interface QrTarget { data class User(val id: Long); data class Group(val id: String); data class Product(val id: String); data object Unknown }`.
- `object QrRouter { fun parse(text: String): QrTarget; fun userCode(id: Long): String = "marktinhome://user/$id" }`.
  - `parse` trims the text and accepts only the `marktinhome` scheme with exactly two path parts.
  - A user id must be a positive Long. Anything else is `Unknown`.
- `@Composable expect fun QrScannerView(modifier: Modifier, onCode: (String) -> Unit, onUnavailable: () -> Unit)`. The Android actual is:
  - a CameraX `PreviewView` in `AndroidView`, bound to the lifecycle;
  - `ImageAnalysis` with `STRATEGY_KEEP_ONLY_LATEST`;
  - ML Kit `BarcodeScanning` limited to `FORMAT_QR_CODE`;
  - it calls `onCode` on the main thread, and unbinds on dispose.
  - Missing camera hardware or a bind failure calls `onUnavailable`.

**Behaviour:**
- **`MyQrScreen`:**
  - my name and avatar;
  - the qrose code for `QrRouter.userCode(me.id)`, at least 240dp on a white background so it scans in dark theme;
  - the text "Scan this code in MarktInHome to chat with me.".
- **`ScanQrScreen`:**
  - **Permission:** it asks for CAMERA with the existing permission helper. If it is denied, it shows "Allow camera access to scan codes." with a button to open the app settings.
  - **Scanning:** with permission, it shows the scanner. The first code moves the ViewModel to `isHandling = true`, and later codes are ignored until the user returns.
  - **Routing:** it routes by `QrTarget`. `User` calls `GET users/{id}` with the existing chat-user use case, then replaces this screen with the chat. The messages are in the Global Constraints.
  - **After a message:** scanning resumes after 2 seconds.

- [ ] **Step 1: Write failing tests:**
  - **`QrRouterTest.qrRouting`** (Review Focus 5), one row per case:
    - `marktinhome://user/12` → User(12);
    - ` marktinhome://group/abc ` → Group("abc");
    - `marktinhome://product/5` → Product("5");
    - `marktinhome://user/-1`, `marktinhome://user/x`, `http://evil/user/1`, `uid123/chat`, `marktinhome://user/1/extra` and `""` → Unknown;
    - `userCode(7) == "marktinhome://user/7"`.
  - **`ScanQrViewModelTest`:**
    - `scannerOpensOnce` (Review Focus 5): the same user code delivered 30 times → one `GET users/{id}` and one navigation event;
    - `deletedUserShowsMessageThenResumes`;
    - `ownCodeShowsMessage`;
    - `unknownCodeShowsMessage`.
- [ ] **Step 2–4:** Run the tests (FAIL), implement, then run all the tests and `assembleDebug` (PASS).
- [ ] **Step 5: Emulator check:**
  - My QR code shows, and is readable in light and dark theme;
  - Scan asks for the camera permission;
  - with the emulator's virtual camera, the preview shows and nothing crashes;
  - denying the permission shows the settings message.
  - Scanning a real code is checked by the controller, with the owner present.
- [ ] **Step 6: Commit** `git commit -m "compose-app: my QR code and QR scanning"`
