# Stage 4 Backend (selling, admin, dashboard) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let any signed-in user sell (create, edit and delete their own products), let admins manage parent categories, sub-categories, trademarks and ads, and give sellers a sales dashboard.

**Architecture:** Write endpoints are added next to the stage 1 read endpoints in the `catalog` package. Admin endpoints live under `/api/v1/admin/**`, gated by role in `SecurityConfig`. A new `dashboard` package runs aggregate SQL over `orders`. One migration, `V4`, adds soft delete to products. QR show/scan needs no backend change: the app reuses `GET users/{id}`.

**Tech Stack:** unchanged from stage 3 (Spring Boot 4.2.1, Java 17, JPA, Flyway, embedded PostgreSQL), plus **jsoup 1.24.1** (`org.jsoup:jsoup`, the newest release on Maven Central on 2026-12-26) for cleaning description HTML.

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md`, sections 6.2, 6.3, 7.3, 7.4 and 9 (stage 4).
- Earlier contracts: `docs/superpowers/plans/2026-12-2{5,6}-stage{1,2,3}-backend.md`.
- Earlier follow-ups: `docs/superpowers/stage{1,2,3}-followups.md`.
- The app plan `docs/superpowers/plans/2026-12-26-stage4-compose-app.md` consumes the contract defined here.

## Global Constraints

- **Stage 1–3 rules still bind:**
  - the response envelope, with every success HTTP 200;
  - errors 401/403/404/409/422, and a 422 carries `data.errors`;
  - paged lists with snake_case `meta` (`page` 1-based, `perPage` default 20, max 50);
  - camelCase DTO records, with explicit JSON `null`;
  - timestamps through `common/Timestamps`;
  - Java 17, no Lombok;
  - no N+1 on any list;
  - readable messages, and a readable 422 text on every field.
- **Schema:** never edit V1–V3. This plan adds `V4__product_soft_delete.sql` only.
- **Selling (spec 7.4):**
  - any signed-in user may sell;
  - only a product's seller edits or deletes it (403 "Only the seller can change this product.");
  - admins get no extra product rights.
- **Admin (spec 7.4):** every `/api/v1/admin/**` request needs `ROLE_ADMIN`. `TokenAuthFilter` grants `"ROLE_" + role`. A signed-in non-admin gets 403 "Only admins can do this.", and no token gets 401. Public reads (`GET categories`, `trademarks`, `ads`) stay as they are.
- **Images:**
  - every image URL a client sends (product images, category, child, trademark and ad images) must be the caller's own `image/*` upload, using the stage 3 `GroupMedia` check;
  - on an edit, a URL the row already holds is accepted unchanged, so imported `http...` URLs survive;
  - a failed check is a 422 on the field, with "Upload the file first.";
  - the image check moves to `common/MediaRules.java` (renamed from `group/GroupMedia`, with the group code updated to use it), so catalog does not depend on group.
- **Description HTML** is cleaned with jsoup on every save. The allowlist is exactly `p, br, b, strong, i, em, u, s, ul, ol, li`, with no attributes. Anything else is stripped, keeping its text. The app renders it with `AnnotatedString.fromHtml`.
- **Money:** `NUMERIC(12,2)`, sent as JSON numbers, in the range 0–9 999 999 999.99. Discounts are computed by the server, never sent by the client.
- **Process:** never run two Gradle builds at once, and never run `./gradlew --stop`. A backend may already be running on port 8080 from a standalone jar; never stop it or the postgres on 54329. Tests use their own embedded postgres.

## Review Focus

1. **Deleting a product that was ordered before** must not fail. Its old orders still show the item's name, and it disappears from every list, search, home row, favorites and carts. Tests: Task 1 `deletedProductLeavesOrdersIntactAndVanishes`, `checkoutRefusesDeletedProduct`.
2. **Another user** can't change or delete a product: 403, and nothing changes. A non-admin can't use any admin endpoint: 403. Tests: Task 1 `onlySellerChangesProduct`; Task 2 `adminEndpointsNeedAdmin`.
3. **A description with `<script>`, `onclick` or `<img src=x onerror=…>`** is saved with only the allowed tags and their text. Test: Task 1 `descriptionHtmlIsCleaned`.
4. **Deleting a category or sub-category that still has products** is refused with 409 and a readable message, never a 500 from the foreign key. Test: Task 2 `categoryWithProductsCannotBeDeleted`.
5. **Dashboard months and days follow the seller's time zone.** An order placed at 23:30 on 31 Jan in Cairo counts in January for `tz=Africa/Cairo`, and an unknown zone is a 422. Only the caller's own ACCEPTED orders count. Test: Task 3 `bucketsFollowTimeZone`, `onlyMyAcceptedOrdersCount`.

---

## File structure

```
backend/src/main/resources/db/migration/V4__product_soft_delete.sql
backend/src/main/java/com/doubleclick/marktinhome/
├── common/MediaRules.java            (moved from group/GroupMedia, + product image list rule)
├── catalog/SellerProductService, SellerProductController, HtmlCleaner
├── catalog/AdminCatalogService, AdminCatalogController
├── catalog/dto/{ProductRequest, ColorRequest, CategoryRequest, ChildCategoryRequest, TrademarkRequest, AdRequest, MyProductDto}
├── dashboard/{DashboardService, DashboardController, DashboardRepository}, dashboard/dto/*
└── dev/DevSalesSeeder.java
backend/src/test/java/.../catalog/{SellerProductIT, AdminCatalogIT}.java, dashboard/DashboardIT.java
```

---

### Task 1: Selling: product create, edit, delete and "my products"

**Files:**
- Create:
  - `V4__product_soft_delete.sql`: `ALTER TABLE products ADD COLUMN deleted_at TIMESTAMPTZ NULL;` plus a partial index `idx_products_live ON products(seller_id, created_at DESC) WHERE deleted_at IS NULL`;
  - `common/MediaRules.java`;
  - `catalog/{SellerProductService,SellerProductController,HtmlCleaner}.java`;
  - `catalog/dto/{ProductRequest,ColorRequest,MyProductDto}.java`.
- Modify:
  - `Product.java` (`deletedAt`);
  - every product read path: `ProductRepository` queries, `ProductService.find/detail`, `HomeService`, the favorites list, `CartService`, and the checkout in `OrderService`;
  - the group services (use `MediaRules`), `support/TestData.java`, `build.gradle.kts` (jsoup).
- Test: `catalog/SellerProductIT.java`.

**Interfaces:**
- **DTOs:**
  - `ColorRequest(@NotBlank @Size(max=64) String name, @Pattern(regexp="^#[0-9A-Fa-f]{6}$") String hex /* nullable */)`.
  - `ProductRequest` fields:
    - `@NotBlank @Size(max=255) String name`;
    - `@Size(max=20000) String descriptionHtml`;
    - `@NotNull @DecimalMin("0") @Digits(integer=10,fraction=2) BigDecimal price`;
    - `@DecimalMin("0") @Digits(integer=10,fraction=2) BigDecimal lastPrice /* nullable → = price */`;
    - `@NotNull String condition /* NEW|USED */`;
    - `@NotNull Long childCategoryId`, `Long trademarkId /* nullable */`;
    - `@NotNull @Size(min=1,max=10) List<String> images`;
    - `@Valid @Size(max=20) List<ColorRequest> colors`;
    - `@Size(max=20) List<@NotBlank @Size(max=64) String> sizes`;
    - `@Size(max=500) String keywords /* comma-separated, as stage 1 stores them */`.
  - `MyProductDto(long id, String name, BigDecimal price, BigDecimal lastPrice, BigDecimal discount, String imageUrl, String condition, String createdAt, String updatedAt)`.
- **Rules:**
  - The discount is `lastPrice > price ? round((lastPrice - price) / lastPrice * 100, 2) : 0`.
  - An unknown `childCategoryId` or `trademarkId` is a 422 on that field ("Choose a sub-category." / "Choose a trademark.").
  - An unknown `condition` is a 422 on `condition`.
  - Images follow the Global Constraints, with a 422 on `images`; zero images is "Add 1 to 10 photos.".
  - Colors and sizes keep the order sent. Duplicate size labels or color names are a 422 on that field.
- **Endpoints:**
  - `POST products`, body `ProductRequest`: returns the stage 1 `ProductDetailDto` (built by `ProductService.buildDetail`). The caller is the seller.
  - `PUT products/{id}`, body `ProductRequest`: returns `ProductDetailDto`.
    - Seller only.
    - It locks the row (`@Lock(PESSIMISTIC_WRITE)`, as stage 3 `PostService.update`).
    - It replaces every field and the image, color and size rows.
    - It sets `updated_at`.
    - `avg_rating` and `rating_count` are never touched.
  - `DELETE products/{id}`: `data: null`.
    - Seller only.
    - It sets `deleted_at` under the row lock, and deletes that product's `cart_items` and `favorites` rows in the same transaction.
    - Ratings, comments and order items stay.
    - A second delete is 404.
  - `GET products/mine?page&perPage`: paged `MyProductDto` of the caller's live products, newest first.
- **Soft-delete visibility:** a product with `deleted_at` set:
  - is 404 on `GET products/{id}`, `PUT` and `DELETE`;
  - is missing from `GET products` (every filter and sort), from home rows, from favorites and from the cart;
  - makes checkout of a cart line that points at it return 409 "A product in your cart is no longer for sale.";
  - still resolves inside order items, which read the product by id without the filter.

- [ ] **Step 1: Write failing tests in `SellerProductIT`:**
  - `createProductRoundTrip`:
    - a create with 3 own images, colors `[{Black,#000000},{Blue,null}]`, sizes `[S,M]`, price 80 and lastPrice 100;
    - `GET products/{id}` shows the same images in order, `discount == 20.00`, `seller.id == me`, and the child and parent categories.
  - `lastPriceDefaultsToPrice`: no lastPrice → `lastPrice == price`, `discount == 0`.
  - `descriptionHtmlIsCleaned` (Review Focus 3): `<p onclick="x">Hi <b>there</b><script>alert(1)</script><img src=x onerror=y><a href="http://e">link</a></p>` is stored as `<p>Hi <b>there</b>link</p>`. jsoup may put whitespace between tags, so compare the result with that whitespace stripped.
  - `validationMessages`, one 422 each, with the field named:
    - blank name → `name`;
    - negative price → `price`;
    - 0 images → `images`;
    - 11 images → `images`;
    - unknown child category → `childCategoryId`;
    - bad hex `#12` → the colors field;
    - condition `BROKEN` → `condition`;
    - duplicate size `M,M` → `sizes`.
  - `imagesMustBeOwnUploads`: another user's image URL → 422 on `images`; an own PDF → 422.
  - `onlySellerChangesProduct` (Review Focus 2): B's `PUT` and `DELETE` → 403 "Only the seller can change this product.", and the product is unchanged.
  - `editReplacesListsAndKeepsRating`:
    - the product is rated 4 by C;
    - a `PUT` with 1 kept image, one new image and sizes `[L]` → exactly those images in order and sizes `[L]`;
    - `avgRating == 4`, and `updatedAt` is later than `createdAt`.
  - `editKeepsLegacyImageUrl`: an `https://firebasestorage.example/x.jpg` image set with JDBC, sent back unchanged → 200.
  - `deletedProductLeavesOrdersIntactAndVanishes` (Review Focus 1):
    - B has the product in the cart and in favorites, and an ACCEPTED order with it;
    - the seller deletes it → 200;
    - `GET products/{id}` → 404, it is missing from `GET products`, the search and `GET home`, and B's cart and favorites are empty;
    - B's `GET orders/mine` still shows the item with its name.
  - `checkoutRefusesDeletedProduct` (Review Focus 1): a cart row inserted with JDBC for a deleted product → checkout returns 409 with that message.
  - `myProductsListsOnlyMineLiveNewestFirst`: A has 3 products and deletes 1, and B has 1 → A's list has 2, newest first, with `meta.total == 2`.
  - `sellingNeedsAuth`: `POST products` with no token → 401.
- [ ] **Step 2: Run** `cd backend && ./gradlew test --tests '*SellerProductIT'`. Expected: FAIL.
- [ ] **Step 3: Implement.** Move `GroupMedia` to `common/MediaRules` and update the group callers. The existing group tests must still pass unchanged.
- [ ] **Step 4: Run** `./gradlew test`. Expected: every test passes (209 before this plan, plus the new ones).
- [ ] **Step 5: Commit** `git commit -m "backend: selling (product create, edit, soft delete, my products)"`

---

### Task 2: Admin catalog: categories, sub-categories, trademarks, ads

**Files:**
- Create: `catalog/{AdminCatalogService,AdminCatalogController}.java`, `catalog/dto/{CategoryRequest,ChildCategoryRequest,TrademarkRequest,AdRequest}.java`.
- Modify: `security/SecurityConfig.java` (`/api/v1/admin/**` → `hasRole("ADMIN")`, and a 403 body with "Only admins can do this."), the entities if they lack setters.
- Test: `catalog/AdminCatalogIT.java` (the admin is `boss@x.com`, from `application-test.yml`).

**Interfaces:**
- **DTOs:**
  - `CategoryRequest(@NotBlank @Size(max=100) String name, @Size(max=1024) String imageUrl, @NotNull @Min(0) @Max(9999) Integer sortOrder)`;
  - `ChildCategoryRequest(@NotNull Long parentId, @NotBlank @Size(max=100) String name, @Size(max=1024) String imageUrl)`;
  - `TrademarkRequest(@NotBlank @Size(max=100) String name, @Size(max=1024) String imageUrl)`;
  - `AdRequest(@Size(max=500) String text, @NotBlank @Size(max=1024) String imageUrl)`.
  - Responses reuse the stage 1 DTOs: `ParentCategoryDto` (with children), `ChildCategoryDto`, `TrademarkDto`, `AdDto`.
- **Endpoints** (all admin-only, each write returns the saved DTO; deletes return `data: null`):
  - **Parent categories:**
    - `POST admin/categories`;
    - `PUT admin/categories/{id}`;
    - `DELETE admin/categories/{id}`: 409 "Move or delete this category's products first." if any product row, including soft-deleted ones, uses one of its children. Otherwise it deletes the category and its children.
  - **Sub-categories:**
    - `POST admin/child-categories`: an unknown `parentId` is a 422 on `parentId`;
    - `PUT admin/child-categories/{id}`: may move the sub-category to another parent;
    - `DELETE admin/child-categories/{id}`: 409 with the same message if any product row uses it.
  - **Trademarks:**
    - `POST admin/trademarks`;
    - `PUT admin/trademarks/{id}`;
    - `DELETE admin/trademarks/{id}`: products keep existing with `trademark` null, through the FK's SET NULL.
    - A duplicate name, compared case-insensitively, is 409 "A trademark with this name already exists.".
  - **Ads:**
    - `POST admin/ads`: `created_by` = the caller;
    - `PUT admin/ads/{id}`;
    - `DELETE admin/ads/{id}`.
  - **For all four:** an unknown `{id}` is 404 with "Category not found." / "Sub-category not found." / "Trademark not found." / "Ad not found.". Images follow the Global Constraints.
- The public `GET categories` order (`sort_order`, then id) is unchanged, so a saved `sortOrder` shows there.

- [ ] **Step 1: Write failing tests in `AdminCatalogIT`:**
  - `adminEndpointsNeedAdmin` (Review Focus 2): a USER's `POST admin/categories`, `admin/trademarks` and `admin/ads` → 403 "Only admins can do this."; no token → 401.
  - `categoryCrud`:
    - the admin creates "Toys" with sortOrder 0 and an own image;
    - it appears first in `GET categories`;
    - a `PUT` rename shows the new name;
    - creating a child "Lego" under it → it is listed in `children`;
    - moving "Lego" to another parent with `PUT` → it is listed there.
  - `categoryWithProductsCannotBeDeleted` (Review Focus 4):
    - deleting a parent or child that a product uses → 409 with the message, and both are still there;
    - after that product is soft-deleted it is still 409;
    - an unused child → 200;
    - an unused parent with children → 200, and the children are gone.
  - `trademarkCrudAndUniqueName`:
    - "Acme" then "acme" → 409;
    - deleting a trademark used by a product → 200, and the product's `trademark` is null.
  - `adCrud`: create, then it shows in `GET ads`; edit the text; delete, then it is gone; a blank imageUrl → 422 on `imageUrl`.
  - `adminImagesMustBeOwnUploads`: a USER's upload URL used by the admin → 422 on `imageUrl`.
  - `unknownIdsAre404`.
- [ ] **Step 2: Run** `./gradlew test --tests '*AdminCatalogIT'`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test`. Expected: every test passes.
- [ ] **Step 5: Commit** `git commit -m "backend: admin catalog (categories, sub-categories, trademarks, ads)"`

---

### Task 3: Seller dashboard

**Files:**
- Create: `dashboard/{DashboardService,DashboardController,DashboardRepository}.java`, `dashboard/dto/{DashboardDto,MonthStat,DayStat,OrderLocation}.java`, `dev/DevSalesSeeder.java`.
- Test: `dashboard/DashboardIT.java`.

**Interfaces:**
- **DTOs:**
  - `MonthStat(int month /* 1..12 */, int orders, BigDecimal sales)`;
  - `DayStat(int day /* 1..31 */, int orders, BigDecimal sales)`;
  - `OrderLocation(long orderId, double latitude, double longitude, String address, String recipientName)`;
  - `DashboardDto` fields:
    - `int year`, `int month`;
    - `List<Integer> years /* years with ≥1 accepted order, newest first; always includes the current year */`;
    - `BigDecimal totalSales /* all time */`, `int totalOrders /* all time */`;
    - `BigDecimal yearSales`, `int yearOrders`;
    - `List<MonthStat> months /* always 12 rows */`;
    - `List<DayStat> days /* one row per day of the chosen month */`;
    - `List<OrderLocation> locations /* the chosen year, newest first, at most 500, only orders with both coordinates */`.
- **Endpoint:** `GET dashboard?year=&month=&tz=`.
  - It needs a signed-in user, and covers the caller's own orders as **seller** with status `ACCEPTED` only.
  - Each order is bucketed by `created_at` converted to `tz`.
  - Defaults: `tz` = `UTC`, `year` and `month` = now in `tz`.
  - An invalid `tz` (`ZoneId.of` throws) is a 422 on `tz` ("Unknown time zone.").
  - `month` outside 1–12 is a 422 on `month`. `year` outside 2000–2100 is a 422 on `year`.
- **SQL:** native queries with `date_part(..., o.created_at AT TIME ZONE :tz)`, using the `(seller_id, status, created_at)` index through a `created_at` range computed in Java from the zone. That is a constant number of queries (no N+1, no per-month query). The service fills empty months and days with zeros.
- **`DevSalesSeeder`** (`@Profile("dev")`, `@Order(3)`):
  - It runs only when `seller@marktinhome.local` has zero ACCEPTED orders.
  - It creates 40 ACCEPTED orders from `buyer@marktinhome.local` to the seller, over the last 14 months, each with 1–2 seller products.
  - Coordinates are around Cairo (30.00–30.10 N, 31.20–31.35 E), with addresses "Sample street N".
  - Use a fixed `Random(42)`. The dashboard has data to show on the phone.

- [ ] **Step 1: Write failing tests in `DashboardIT`** (insert orders with JDBC, setting `created_at`, `status`, `total` and coordinates directly):
  - `onlyMyAcceptedOrdersCount` (Review Focus 5):
    - seller S has ACCEPTED orders of 100 and 50, one PENDING of 70 and one CANCELLED of 30;
    - another seller has an ACCEPTED order of 999;
    - S's dashboard shows `totalSales == 150` and `totalOrders == 2`;
    - B's dashboard as a buyer shows 0.
  - `monthsAndDaysFilled`: orders on 2026-03-05 (two) and 2026-07-20 → `year=2026&month=3`:
    - `months` has 12 rows, and month 3 has orders 2;
    - `days` has 31 rows, and day 5 has orders 2;
    - `yearOrders == 3`, `years` contains 2026.
  - `bucketsFollowTimeZone` (Review Focus 5): an order at `2026-01-31T21:30:00Z`, which is 23:30 in Cairo → with `tz=Africa/Cairo` it counts in month 1; with `tz=Asia/Tokyo` it counts in month 2; `tz=Mars/Base` → 422 on `tz`.
  - `locationsOnlyWithCoordinates`: of 3 orders in the year, 1 has null coordinates → 2 locations, newest first.
  - `badMonthIs422` (`month=13`), `dashboardNeedsAuth` (401).
- [ ] **Step 2: Run** `./gradlew test --tests '*DashboardIT'`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test`. Expected: every test passes.
- [ ] **Step 5: Commit** `git commit -m "backend: seller dashboard and dev sales data"`
