# Backend on MySQL/MariaDB (XAMPP): decisions and follow-ups

Branch `rebuild/mysql`, plan `docs/superpowers/plans/2026-12-26-mysql-backend.md`. Done 2026-12-26 at the owner's request: "save database in XAMPP in phpMyAdmin like TeacherOnline".

## What changed
- **Database:** the backend uses XAMPP's MariaDB, `marktinhome_db` on `localhost:3306`, which you can browse in phpMyAdmin. It no longer uses an embedded PostgreSQL.
- **Settings:** they live in `backend/.env`, like TeacherOnline, and git ignores that file. `backend/.env.example` is the committed template.
  - If `.env` isn't found, the backend falls back to XAMPP's defaults (`root`, empty password), so it also starts from IntelliJ.
- **Schema:** one MariaDB migration, `V1__schema.sql`, replaces the five PostgreSQL ones. Flyway creates every table on first start, and the dev seeders fill in sample data.
- **The API and the app:** unchanged.
- **Tests:** each test group creates its own `mih_test_...` database in XAMPP and drops it afterwards. XAMPP's MySQL must be running.

## Decisions taken on your behalf
1. **Two database-only renames,** because both names are reserved words in MySQL: `products.condition` → `product_condition`, and table `groups` → `community_groups`. The API names are unchanged. Cost if wrong: none.
2. **Text comparison rules:**
   - Text comparisons ignore case and accents ("Café" = "Cafe"). Emoji stay distinct.
   - Old Firebase keys, login token hashes, chat message ids, and cart and order colour/size are exact (case-sensitive), as on PostgreSQL.
   - Cost if wrong: two trademark names that differ only by accents get the "already exists" message.
3. **Trademark names now ignore case.** This closes the stage 4 "Acme" / "acme" race. Cost if wrong: none.
4. **The conversation pair check moved into the code.** The database check was removed because MySQL 8 rejects it; the code already stores each pair the same way round. Cost if wrong: no database-level guard.
5. **Search:** product, user and group search all match every word you type, in any order, ignoring case. User and group search used to need the exact phrase. Cost if wrong: none.
6. **The dashboard groups sales by your time zone in Java,** because XAMPP's MariaDB has no time-zone tables. Cost if wrong: none.
7. **Tests run in Cairo time,** so time-zone mistakes can't hide on a machine set to UTC. Cost if wrong: none.
8. **The final review's batch was included:**
   - setting defaults so the backend starts outside `backend/`;
   - a MySQL 8 hosting note in the README and `.env.example`;
   - the emoji-safe comparison rule;
   - two safety annotations.

   Cost if wrong: none.

## Hosting later on MySQL 8 (for example Hostinger)
- Keep the `jdbc:mariadb://host:3306/db` address. The MariaDB driver talks to MySQL 8, and a `jdbc:mysql://` address is refused.
- Create the database in the hosting panel first, and remove `createDatabaseIfNotExist`.
- Never edit `V1__schema.sql` after deploying. Changes go in V2 and later.

## Reviews
- **All four tasks** were approved first time.
- **The whole-branch review** found nothing critical. It flagged two important items, startup outside `backend/` and the hosting note, and both were fixed in the final batch.

## Deferred minor items
- **Test setup:**
  - a test database address that includes a database name builds a broken address;
  - every connection error says "Start MySQL";
  - the table reset is a little slow (about 0.3 s per test);
  - the test-database default collation is still the old rule (tables set their own, so no effect).
- **Untested paths, behaviour correct by reading:**
  - category delete through the database-key fallback;
  - dashboard map bounds at a year boundary;
  - the 8-word search cap;
  - `!` in search text;
  - a real double-send race;
  - a chat-insert key error reaching the 409;
  - read-marker conflict values in the importer.
- **MySQL 8 hosting:** the `VALUES()` upsert form is deprecated in MySQL 8.0.20+. It still works, and it's the only form MariaDB also accepts.
- **Under load:** a database deadlock or lock timeout shows as a server error (500), as before. A retry could be added later.
- **Import limits:** an imported chat message longer than 64 KB is skipped and listed in the import report.
- **Old local data:** `backend/data/pg` (the old PostgreSQL test data) is still on disk. Delete it whenever you like.
