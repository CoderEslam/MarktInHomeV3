# MarktInHome backend

Spring Boot 4 (Java 17) API for the MarktInHome app, with PostgreSQL migrated by Flyway.

- Run it in development: `./gradlew bootRun` (profile `dev`, embedded PostgreSQL in `data/pg`).
- Run the tests: `./gradlew test` (the tests start their own embedded PostgreSQL).
- Build the jar: `./gradlew bootJar` → `build/libs/marktinhome-backend-0.0.1.jar`.

## How to import

The importer copies the old app's Firebase Realtime Database into PostgreSQL. It is safe to run twice on the same
file: the second run updates rows in place and adds nothing.

1. **Export from Firebase.** In the Firebase console, open Realtime Database, click ⋮ (top right of the data view),
   then **Export JSON**. Save the file, for example as `firebase-export.json`.
2. **Stop the running backend first.** The importer and the backend both use the embedded PostgreSQL in
   `backend/data/pg`, and only one of them can hold it.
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
5. **Tell users to use "Forgot password".** Old passwords are never imported, so an imported user signs in by
   choosing "Forgot password" in the app, setting a new password with the reset code, and then signing in with
   their old email.
