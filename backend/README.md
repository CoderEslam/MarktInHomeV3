# MarktInHome backend

Spring Boot 4 (Java 17) API for the MarktInHome app, with its database in XAMPP's MySQL (MariaDB), migrated by
Flyway.

## Database (XAMPP)

1. **Start MySQL in the XAMPP Control Panel** (port 3306, user `root`, empty password: XAMPP's defaults).
2. **Create `backend/.env`** by copying `backend/.env.example`. It holds the database URL, user and password
   (`SPRING_DATASOURCE_*`), the admin emails, the push credentials file and the test database settings
   (`TEST_DATASOURCE_*`). Change it only if your MySQL isn't XAMPP's default. `.env` is never committed.
3. **Start the backend.** On first start it creates the `marktinhome_db` database and its tables.
4. **See the data in phpMyAdmin:** open <http://localhost/phpmyadmin> and pick `marktinhome_db` on the left.

## Commands

- Run it in development: `./gradlew bootRun` (profile `dev`, which also seeds demo data).
- Run the tests: `./gradlew test`. XAMPP MySQL must be running: each test context creates its own throwaway
  `mih_test_…` database and drops it when it finishes.
- If a test run is killed, leftover `mih_test_*` databases can be dropped in phpMyAdmin.
- Build the jar: `./gradlew bootJar` → `build/libs/marktinhome-backend-0.0.1.jar`.

## Hosting on MySQL 8

- Keep the `jdbc:mariadb://host:3306/db` scheme: the MariaDB driver talks to MySQL 8, and a `jdbc:mysql://` URL is
  refused by this driver.
- On shared hosting create the database in the panel first (`createDatabaseIfNotExist` needs CREATE rights) and drop
  that parameter from the URL.
- Never edit `V1__schema.sql` once deployed: put changes in `V2` and later migrations.

## How to import

The app may be slow while an import runs; run the import before people use the app.

The importer copies the old app's Firebase Realtime Database into the database. **Run it once, into a database
before the app is used.** Running it again on the same file straight away changes nothing: rows are updated in
place and no duplicates are added. A re-run after people have used the app, though, resets or restores data from the
export:

- **Overwritten from the export:** edited profiles, product names, prices and descriptions, product colours and sizes
  (re-inserted), recent searches (replaced), cart quantities, and group and post text.
- **Brought back:** old posts, comments, groups, reactions, favourites and cart lines that were deleted in the app.
- **Chat reads** move to the newest imported message, so newer messages sent in the app can become read.

**Existing accounts:** if the database already has an account with an old user's email (case-insensitive) and that
account was made in the new app (it has no legacy id), the importer claims it for the old user instead of skipping
them. The account keeps its password, role and every profile field already set; only blank name, phone, address
and picture are filled from the export, and an admin email still makes it ADMIN. Everything the old user owned
(products, orders, chats, posts …) is imported under that account. An email that belongs to a different old user is
skipped with "email already used".

1. **Export from Firebase.** In the Firebase console, open Realtime Database, click ⋮ (top right of the data view),
   then **Export JSON**. Save the file, for example as `firebase-export.json`.
2. **Start MySQL in XAMPP.** The import writes into the database named in `backend/.env` (`marktinhome_db`).
   The backend can keep running while you import: the database server serves both.
3. **Run the import** from the `backend` directory:

   ```
   java -jar build/libs/marktinhome-backend-0.0.1.jar --spring.profiles.active=dev,import --import.file=<path to firebase-export.json>
   ```

   It starts no web server, imports, prints a summary and exits: code `0` when the import finished, `1` when the file
   can't be read or parsed, or when the import stopped part-way (for example, the database went away).
4. **Read the report.** The log shows the rows written per table and the skips grouped by reason. Every skipped
   record is written, one per line (`path<TAB>reason`, such as `product/-Nabc	user uid123 not found`), to
   `import-report.txt` in the working directory. One bad record never stops the import; it becomes one line there.
   Old stories are all listed as "story expired": they lasted 24 hours, so none is imported.
   The imported rows are visible in phpMyAdmin under `marktinhome_db`.
5. **Tell users to use "Forgot password".** Old passwords are never imported, so an imported user signs in by
   choosing "Forgot password" in the app, setting a new password with the reset code, and then signing in with
   their old email.
