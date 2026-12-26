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
- **Firebase importer.** It reads the old Realtime Database export and writes it into PostgreSQL. How to run it is in `backend/README.md`.
  - **What it imports:** users, categories, trademarks, ads, products (with photos, colours and sizes), ratings, comments, favourites, recent searches, carts, orders, chats, groups, posts, reactions, group comments, replies and comment likes.
  - **What it skips:** stories, because they had all expired. A record that can't be mapped is skipped too, with a reason in `import-report.txt`.
  - **Passwords** are never read. Imported users set one through "Forgot password".

### How to run your import (when you have the export)
1. In the Firebase console, open Realtime Database, then **⋮ → Export JSON**.
2. Stop the running backend, because the importer uses the same database files.
3. From `backend/`, run `java -jar build/libs/marktinhome-backend-0.0.1.jar --spring.profiles.active=dev,import --import.file=<path to export>`.
4. Read `import-report.txt` for anything skipped.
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
- **Before your real run:** one manual `dev,import` run against a copy of `backend/data/pg`, not the live one.
