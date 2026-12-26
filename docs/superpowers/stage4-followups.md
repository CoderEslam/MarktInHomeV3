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

## App (done: commits 58491ae..c945332)

**Tests:** 491, 0 failures. **Build:** `assembleDebug` succeeds.

### What stage 4 adds to the app
- **Selling.** In Profile, "My products" opens a paged list of your own products.
- **Product editor.** Covers:
  - up to 10 photos, with the first photo as the cover;
  - name, price and old price;
  - condition;
  - parent category, then sub-category;
  - trademark;
  - colours, chosen from 12 swatches or "No swatch";
  - sizes and keywords;
  - a formatted description with bold, italic, underline, strikethrough and lists.
- **Your own product's page** shows Edit and Delete.
- **Admin screens.** Profile shows an "Admin" section, to admins only. It has:
  - Categories, with expandable sub-categories;
  - Trademarks;
  - Ads.

  One shared form adds and edits all of them.
- **Sales dashboard**, for everyone:
  - total sales;
  - the year's sales and orders;
  - a bar chart of orders or sales by month;
  - a bar chart by day for the chosen month;
  - a map of buyer locations.
- **QR codes.** "My QR code" shows a code for chatting with you. "Scan a QR code" opens:
  - the chat with that person;
  - or the group;
  - or the product.

  Old-app codes and codes from other apps show "This QR code isn't from MarktInHome.".

### Rulings (decisions taken on the owner's behalf)
1. **Colour and size errors.** The app shows them under the colours or sizes field, matching the server's error key by its prefix. Cost if wrong: an error shows as a general message instead.
2. **No device checks yet.** Builders did no emulator or device checks: the backend was stopped and no emulator was running, and builders never touch your phones. These checks move to a session with you (see below). Cost if wrong: UI problems are found later instead of per task.
3. **The rich-text editor stays off a pre-release library.** It would have pulled the app onto a pre-release Material 3 (1.11.0-alpha07). That dependency is excluded, so the app stays on the stable 1.9.0, and only the editor parts that don't need it are used. The final review confirmed the editor doesn't need it. Release builds aren't minified, so nothing breaks there. Re-check this if minification is ever turned on. Cost if wrong: a crash in the editor, fixed by removing the exclusion.
4. **What the editor checks before sending.** It requires a photo, a name, a category and a price, as the plan's own test requires. Cost if wrong: none.
5. **Editing from My products.** The app first loads the full product, because a list row holds only a summary. Cost if wrong: one extra request per edit.
6. **Camera library version.** The scanner uses CameraX 1.6.2 rather than 1.7.0, because 1.7.0 needs Android 7 or later and the app supports Android 6. This was the plan's stated fallback. Cost if wrong: none.
7. **After a scan.** The scanned code replaces the scanner screen, so Back returns to Profile instead of a camera that would read the same code again. Cost if wrong: one extra tap to scan again.
8. **The final fix batch.** It also included cheap fixes you'd notice:
   - day bars no longer announce themselves as buttons to screen readers;
   - your favourite and rating stay after an edit;
   - the dashboard keeps the year and month you picked while it loads;
   - commas are removed from keywords;
   - deleting an already-deleted product shows "no longer for sale";
   - the camera permission isn't asked twice when you rotate.

   Cost if wrong: none.

### Reviews
- **Task 1** (data), **Task 2** (selling), **Task 3** (admin) and **Task 5** (QR) were approved first time.
- **Task 4** (dashboard) needed one fix: its late-answer test didn't really test the guard.
- **The whole-app review** found nothing critical. It flagged four things you'd notice, plus one risk to confirm:
  - an ad conflict showed nothing;
  - group QR ids weren't checked;
  - the photo-limit text said "post";
  - Google Play would have hidden the app from phones with fixed-focus cameras;
  - the risk: combined bold and italic might be lost on save. A test confirmed the editor saves it correctly.

  All of these were fixed in one batch.

### To check on a phone or emulator, with you
- **Products:**
  - Create a product with 2 photos, a colour, sizes and a bold description. It should appear in My products and on its page.
  - Edit the price and check the discount shows.
  - Delete the product and check it leaves the list.
- **Admin:**
  - As admin, add the category "Toys" with a sub-category "Lego".
  - Rename a trademark and add an ad.
  - Try to delete "Electronics": the "products first" message should show.
  - As the seller, check the Admin section is hidden.
- **Dashboard:**
  - Bars, totals and the Cairo markers show, using the sample sales.
  - Change the year and month.
  - Check that the map inside the scrolling page is usable.
- **QR codes:**
  - My QR code is readable in light and dark theme.
  - Scanning asks for the camera.
  - Scanning the other phone's code opens the chat.
  - Denying the camera shows the settings message.

**Camera and photo picker on your phones:** only with you present.

### Deferred minor items
- **Product editor (Task 2):**
  - Not tested: the guard that keeps an untouched description from counting as a change, and Discard during an upload. Pressing Discard after the save has started still creates the product, the same as in the post editor.
  - Display and input: prices round half to even, and very large prices with decimals show in scientific notation in the form.
  - Feedback: the editor toolbar's on/off state isn't announced to screen readers, and no progress shows while a row loads for editing.
  - Messages: a dismissed refresh error can come back.
- **Data layer (Task 1):**
  - No failing-test run was captured before the code was written.
  - The update test checks only the method and path.
  - The dashboard's 403 and 404 answers aren't tested.
- **Admin (Task 3):**
  - Not tested: picking a photo then leaving.
  - The collapse icon reuses the reactions arrow.
  - The parent dropdown's label shows before the parents load.
  - Home and the product editor don't refresh after admin edits.
- **Dashboard (Task 4):**
  - Several orders at the same address zoom the map all the way in.
  - The map sits inside a scrolling page.
  - A phone set to an offset-style time zone falls back to UTC.
  - Retry repeats the last request, and the chart keeps highlighting the last month shown while it loads.
- **QR (Task 5):**
  - While a deleted user's code stays in view, it is looked up again every 2 seconds.
  - The camera permission is asked before the no-camera check.
  - The camera permission state is saved with the default saver, which iOS may reject.
- **Keywords:** "a,b" becomes "ab".
