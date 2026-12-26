# Stage 5: decisions made during the build, and follow-ups

Branch `rebuild/stage-5`, stacked on `rebuild/stage-4`. Plans:
- `docs/superpowers/plans/2026-12-26-stage5-backend.md`
- `docs/superpowers/plans/2026-12-26-stage5-compose-app.md`

## Backend (done: commits 6d4efc3..3f4b7b3, 274 tests passing)

### What stage 5 adds on the server
- **Checkout check.** The colour and size check at checkout now makes at most two database lookups, whatever the size of the cart. This was the item parked in stage 4.
- **Link lookup.** `GET links/{kind}/{key}` turns a product, group, post or user link into its new numeric id. It accepts a new id or an old Firebase key, including keys with `:`.
  - Old share links and old QR codes resolve through it.
  - A deleted product, or anything missing, answers 404 "This link doesn't point to anything in MarktInHome.".
- **Firebase importer.** It reads the old Realtime Database export and writes it into the database (XAMPP MariaDB since 2026-12-26; PostgreSQL when it was built). How to run it is in `backend/README.md`.
  - **What it imports:** users, categories, trademarks, ads, products (with photos, colours and sizes), ratings, comments, favourites, recent searches, carts, orders, chats, groups, posts, reactions, group comments, replies and comment likes.
  - **What it skips:** stories, because they had all expired. A record that can't be mapped is skipped too, with a reason in `import-report.txt`.
  - **Passwords** are never read. Imported users set one through "Forgot password".

### How to run your import (when you have the export)
1. In the Firebase console, open Realtime Database, then **⋮ → Export JSON**.
2. Start MySQL in XAMPP. The import writes into `marktinhome_db` (set in `backend/.env`), and the backend can keep running: since the move to XAMPP MariaDB on 2026-12-26 you no longer stop it first.
3. From `backend/`, run `java -jar build/libs/marktinhome-backend-0.0.1.jar --spring.profiles.active=dev,import --import.file=<path to export>`.
4. Read `import-report.txt` for anything skipped, and look at the rows in phpMyAdmin (`marktinhome_db`).
5. Run it **once, before using the app**. A later re-run overwrites edits made in the app and brings back old content that was deleted since; the README lists exactly what.

### Rulings (decisions taken on your behalf)
1. **The importer's run helper.** It is `importFile(file, reportDir)`, and tests call it instead of exiting the JVM. Cost if wrong: a renamed helper.
2. **The re-run test counts every table** in the schema. Cost if wrong: none.
3. **Two items from the Task 3 review moved into Task 4.**
   - An unexpected error, such as the database being unreachable, now writes the report and exits with code 1.
   - A test proves that a record failing halfway leaves nothing behind.

   Cost if wrong: a slightly larger task.
4. **Your own account is claimed, not skipped.** If you registered in the new app with the same email as an old account, the import links the old data to that account.
   - It keeps your password and role, and fills only empty profile fields.
   - An email that already belongs to a different old account is still skipped.

   The plan said to skip every clash. The final review showed that would drop all your old products, orders and chats. Cost if wrong: old data attaches to whoever registered that email in the local database, which is only you.

**Builder choices the reviews accepted:**
- The import runs without the web server, so the security setup is skipped in that mode. The app itself is exactly as before.
- Each record runs in its own savepoint.
- Re-runs never change passwords, admin roles, order status or deleted marks.
- Coordinates need a decimal point.
- An empty post is skipped.
- Chat reads point at the newest imported message.

### Reviews
- **Task 1** (checkout check), **Task 2** (links) and **Task 3** (importer, catalog) were approved first time.
- **Task 4** (importer, orders, chat and groups) needed one fix: replies now stay one level deep, and a clash between old keys becomes a skip instead of changing an existing comment.
- **The whole-backend review** found nothing critical. It load-tested 40,000 records in one step, which took about 15 seconds. It flagged three important items, all fixed in one batch:
  - a "delete for me" chat message could import as deleted for both people;
  - the email clash (ruling 4);
  - the README overstated how safe a re-run is.

### Deferred minor items
- **Checkout:**
  - variable names in the batched check;
  - a repeated guard;
  - no test for which stale line is reported first when two are stale.
- **Links:**
  - the numeric-or-old-key rule is written in three places;
  - no tests for an unknown upper-case kind, key `0`, or a key over 18 digits.
- **Importer:**
  - report counts mix "records processed" and "rows inserted" (favourites);
  - a price of `-0.004` imports as 0.00;
  - no test for the price ceiling;
  - admin-email parsing is duplicated;
  - a blank colour name shifts the names after it (the plan's parse rule);
  - a contact phone over 30 characters is cut instead of skipped;
  - the location pattern is copied from chat;
  - after a stop mid-step the summary can overstate counts (the exit code is still 1);
  - replies don't compare their group key with the parent's group;
  - no test for a post whose group node is absent from the file;
  - a reply moved to another parent in a newer export is skipped;
  - no test for a claim refused because the old user was already imported elsewhere.
- **Before your real run:** one manual `dev,import` run against a copy of your database, not the live one (for example, point `SPRING_DATASOURCE_URL` in `backend/.env` at a scratch database for that run).

## App (done: commits 2b54243..d888f10)

**Tests:** 510, 0 failures, from a fresh uncached run on the final commit. **Build:** `assembleDebug` succeeds.

### What stage 5 adds to the app
- **Links from other apps.** A link tapped in another app opens MarktInHome at the right screen. That covers new `marktinhome://` links and the old app's `https://www.market.doubleclick.com/...` links (product, group and post). Android shows a chooser for the web ones, because there is no verified domain yet (spec 8.4).
- **Signed out.** A link tapped while signed out waits until you sign in, then opens. Signing out drops it.
- **Old keys.** A link with an old Firebase key shows a short loading screen while the server looks it up, then opens the target.
  - If nothing matches, it shows "This link doesn't point to anything in MarktInHome.".
  - A link to yourself shows "This is your own code.".
- **Old QR codes.** The scanner now opens old QR codes too: `<uid>/chat` opens that chat and `<groupId>/group` opens that group.
- **Polish:**
  - the group feed no longer jumps to the top on a later return;
  - the Groups list updates its post counts after a delete;
  - keywords "a,b" become "a b";
  - Home and the product editor refresh after an admin edit;
  - the scanner stops re-checking a deleted account's code;
  - the dashboard map no longer zooms all the way in when every order comes from one address.

### Rulings (decisions taken on your behalf)
1. **The resolver screen** was added in two steps: Task 2 created it and Task 3 filled it in. Cost if wrong: none.
2. **The resolver screen's parameter** is called `linkKey`, because the screen library already uses `key`. Cost if wrong: a rename.
3. **Added to the polish task:** a link to your own profile shows "This is your own code." instead of opening a chat with yourself, like the scanner. Cost if wrong: one small fix.
4. **The Groups list quietly reloads after a post is deleted,** keeping the rows you can see. The delete event doesn't say which group the post was in, so the count can't be updated on its own. Cost if wrong: one extra list request per delete.
5. **A deleted account's code stays ignored** until you close the scanner. Reopening it starts fresh. Cost if wrong: a restored account's code needs the scanner reopened.
6. **The final batch included four small review items:**
   - web pages can no longer trigger the notification-tap path;
   - the link screen loads the same way as other screens;
   - out-of-date test comments are corrected;
   - tapping the same link twice still stacking two screens is parked (see below).

   Cost if wrong: none.

**Parked:** tapping the same link twice opens two copies of the screen, so Back steps through both. Fixing it means teaching the tabs to match product, group and post screens, which is a new navigation rule.

### Reviews
- **Tasks 1–3** (link lookup, link reader, opening links) were approved first time.
- **Task 4** (polish) needed one small round: a test that the scanner still retries after a network error, plus a corrected comment and a test name.
- **The whole-app review** found nothing critical or important and said the branch is ready to merge. It also checked that the reader handles every link and QR format the old app actually produced.

### To check on a phone or emulator, with you
- **Each link, from a cold start:**
  - `adb shell am start -a android.intent.action.VIEW -d "marktinhome://product/1"` opens the product;
  - an old `https://www.market.doubleclick.com/product/<imported key>` link opens it after the import;
  - `.../product/NoUrl` opens the app with nothing on screen.
- **While signed out:** the same link opens after you sign in.
- **Old QR code:** scan one from the old app (`<uid>/chat`) with the other phone.
- **Polish checks:**
  - the feed's scroll after posting;
  - the Groups count after a delete;
  - the dashboard map with one address.

### Deferred minor items
- **Links:**
  - a link sent without "new task" by some chat apps opens a second app window (fix later with a hand-off into our own window);
  - the polish task's scroll helper is called directly by the screen;
  - the resolver re-checks a link if you return to it after more than 5 seconds (it is normally replaced right away);
  - an unused loading flag, and an uncommented "empty answer = gone".
- **Tests:**
  - a few link shapes are checked only by reading the code: web `group/abc`, `product/x/y`, `something/chat/extra`, `//`, `USER/1`, `/uidA/7`;
  - some names, comments and index access;
  - the own-code snackbar wiring is not unit-tested.
- **Admin refresh:**
  - an admin edit that arrives during a load is dropped;
  - the editor test doesn't check that the form survives a failed quiet reload.
