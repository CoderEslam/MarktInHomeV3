# Stage 4: decisions made during the build, and follow-ups

Branch `rebuild/stage-4`, stacked on `rebuild/stage-3`. Plans:
- `docs/superpowers/plans/2026-12-26-stage4-backend.md`
- `docs/superpowers/plans/2026-12-26-stage4-compose-app.md`

## Backend (done: commits ab8916d..491db44, 245 tests passing)

### What stage 4 adds on the server
- **Selling.** Any signed-in user can:
  - create, edit and delete their own products;
  - see a "my products" list.
- **Deleting a product hides it.** The product is marked deleted rather than erased.
  - Old orders still show the item.
  - It disappears from search, home, carts and favourites.
- **Admin catalog.** Parent categories, sub-categories, trademarks and ads. Only admin accounts can use these endpoints.
- **Seller dashboard.**
  - Sales by month and by day, all-time and yearly totals, and buyer locations.
  - It counts accepted orders only, grouped in the seller's own time zone.

### Rulings (decisions taken on the owner's behalf)
1. **Dev sales data runs last.** It is created after the existing dev seed data, so the seller account has products to sell. Cost if wrong: none.
2. **Adding to the cart waits for a delete.** "Add to cart" waits for a seller's delete that is in progress, and then refuses the item. Otherwise a deleted item could hide in a cart and block checkout for good. Cost if wrong: an add waits a moment behind a delete.
3. **Checkout re-checks colour and size.** If the seller removed the colour or size in a cart line, checkout stops with a message that names the product, and the line stays visible so it can be removed. The final reviewer suggested waiting for a later stage; I included it because buyers would notice it. Cost if wrong: none.
4. **Parked: extra lookups at checkout.** The colour/size check does one or two database lookups per cart line, where the project rule asks for a fixed number. Carts are small, so this is parked and is the first fix in stage 5. It needs two batched lookups. Cost if wrong: a few extra queries per checkout until then.
5. **Parked: wasted work in the order-size check.** In a cart with several sellers, the check can write orders for the earlier sellers before refusing, and the database then undoes them. Nothing is saved and the cart is unchanged; it is only wasted work. Cost if wrong: none for users.

### Other choices worth knowing
- **Deleting a category or sub-category is refused** while any product row uses it, including deleted products. A hard delete would break old orders.
- **Description HTML is cleaned on the server.** Only paragraphs, line breaks, bold, italic, underline, strikethrough and lists are kept, with no attributes. Links and scripts are removed.
- **Only named time zones are accepted** by the dashboard, such as `Africa/Cairo`. A plain offset like `+02:00` is refused, because the database reads the sign of a plain offset backwards and would put orders in the wrong month.
- **"That conflicts with a recent change. Please try again."** now shows only for real clashes, such as a duplicate or something deleted at the same moment. Other database errors are server errors again, so they show up as bugs.
- **An order too large to store** is refused at checkout with "This order is too large. Lower the quantities and try again.".

### Reviews
- **Task 1** needed one fix: the cart race in ruling 2.
- **Task 2** was approved first time.
- **Task 3** needed one fix: the time-zone offsets above.
- **The whole-backend review** found nothing critical. It flagged one important item, the clash message hiding real errors, plus the order-size overflow. Both were fixed with the minor items in one batch.

### Deferred minor items
- **Code structure:**
  - The shared image check (`common/MediaRules`) still imports two group types.
  - Building a category's response loads the whole sub-category table.
- **Races and checks:**
  - A rating or a favourite racing a product delete can leave a hidden row. Nothing reads it.
  - A non-seller sending an invalid edit gets 422 rather than 403.
  - Two admins creating "Acme" and "acme" at the same moment can both succeed. A later migration can add a unique index on the lower-case name.
  - A time zone Java knows but the database doesn't would give a 500. The zone list is also copied on every dashboard request.
- **Test gaps:**
  - an "accept" call without a status check;
  - colours not asserted after an edit;
  - admin image checks for sub-categories and trademarks;
  - the dashboard's year order, a leap day, and the dev sales seeder.
- **Small polish:**
  - A fully qualified `Set` in one place.
  - Duplicate colour and size names are compared case-sensitively, which matches the cart.
  - The admin 403 message is chosen by URL prefix.
- **For the app:** a validation error on one colour or size comes back under a key like `colors[1].hex` or `sizes[0]`. The app's field mapper needs to match these by prefix.
