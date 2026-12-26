package com.doubleclick.marktinhome.importer;

import com.doubleclick.marktinhome.support.ApiTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.AbstractDataSource;

import javax.sql.DataSource;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(OutputCaptureExtension.class)
class CatalogImportTest extends ApiTestBase {

    static final String FIXTURE_PASSWORD = "Plain-Old-Pa55word!";

    @Autowired JdbcTemplate jdbc;
    @Autowired FirebaseImporter importer;
    @Autowired CatalogImport catalog;
    @Autowired SocialImport social;

    @BeforeEach
    void existingAccount() {
        jdbc.update("insert into users (name, email) values ('Existing', 'taken@x.com')");
    }

    static Path fixture() throws Exception {
        return new ClassPathResource("import/firebase-export.json").getFile().toPath();
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private long id(String table, String legacyId) {
        return jdbc.queryForObject("select id from " + table + " where legacy_id = ?", Long.class, legacyId);
    }

    @Test
    void importsCatalog() throws Exception {
        importer.run(fixture());

        assertEquals(3, count("users"));
        assertEquals(2, count("parent_categories"));
        assertEquals(3, count("child_categories"));
        assertEquals(2, count("trademarks"));
        assertEquals(1, count("advertisements"));
        assertEquals(4, count("products"));
        assertEquals(4, count("product_images"));
        assertEquals(3, count("product_colors"));
        assertEquals(3, count("product_sizes"));
        assertEquals(3, count("product_ratings"));
        assertEquals(2, count("product_comments"));
        assertEquals(2, count("favorites"));
        assertEquals(22, count("recent_searches"));
        assertEquals(2, count("cart_items"));

        assertEquals(3, jdbc.queryForObject("select sort_order from parent_categories where legacy_id = '-Npar1'", Integer.class));
        assertEquals(0, jdbc.queryForObject("select sort_order from parent_categories where legacy_id = '-Npar2'", Integer.class));
        assertEquals("sam@shop.com", jdbc.queryForObject("select email from users where legacy_id = 'uidSeller'", String.class));
        assertNull(jdbc.queryForObject("select created_by from advertisements", Long.class));

        // the legacy variant: one Image, no type, plain-text keywords, lastPrice below price
        long lamp = id("products", "-Nprod3");
        assertEquals(List.of("https://x/lamp.png"),
                jdbc.queryForList("select url from product_images where product_id = ?", String.class, lamp));
        Map<String, Object> lampRow = jdbc.queryForMap("select * from products where id = ?", lamp);
        assertEquals("NEW", lampRow.get("product_condition"));
        assertEquals("lamp light", lampRow.get("keywords"));
        assertNull(lampRow.get("trademark_id"));
        assertEquals(0, new BigDecimal("40.00").compareTo((BigDecimal) lampRow.get("last_price")));
        assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) lampRow.get("discount")));

        long shirt = id("products", "-Nprod1");
        Map<String, Object> shirtRow = jdbc.queryForMap("select * from products where id = ?", shirt);
        assertEquals(id("trademarks", "-Ntm1"), ((Number) shirtRow.get("trademark_id")).longValue());
        assertEquals(id("users", "uidSeller"), ((Number) shirtRow.get("seller_id")).longValue());
        assertEquals(id("child_categories", "-Nch1"), ((Number) shirtRow.get("child_category_id")).longValue());
        assertEquals("shirt red cotton", shirtRow.get("keywords"));
        assertEquals(0, new BigDecimal("33.33").compareTo((BigDecimal) shirtRow.get("discount")));
        String description = (String) shirtRow.get("description_html");
        assertTrue(description.contains("<b>cotton</b>"), description);
        assertFalse(description.contains("<html"), description);
        assertFalse(description.contains("<script"), description);
        assertFalse(description.contains("style="), description);
        assertFalse(description.contains("onclick"), description);
        assertEquals(List.of("https://x/a.png?b=1", "https://x/c.png"), jdbc.queryForList(
                "select url from product_images where product_id = ? order by position", String.class, shirt));
        List<String> colors = jdbc.queryForList(
                "select concat(name, '=', hex) from product_colors where product_id = ? order by position", String.class, shirt);
        assertEquals(List.of("Red=#FF0000", "Green=#00FF00"), colors);
        assertEquals(List.of("S", "M", "L"), jdbc.queryForList(
                "select label from product_sizes where product_id = ? order by position", String.class, shirt));

        long shoes = id("products", "-Nprod2");
        assertEquals("USED", jdbc.queryForObject("select product_condition from products where id = ?", String.class, shoes));
        assertEquals(id("trademarks", "-Ntm2"),
                jdbc.queryForObject("select trademark_id from products where id = ?", Long.class, shoes));
        assertEquals(0, new BigDecimal("80.50").compareTo(
                jdbc.queryForObject("select last_price from products where id = ?", BigDecimal.class, shoes)));
        assertEquals("#0000FF=#0000FF", jdbc.queryForObject(
                "select concat(name, '=', hex) from product_colors where product_id = ?", String.class, shoes));

        long admin = id("users", "uidAdmin");
        List<String> searches = jdbc.queryForList(
                "select query from recent_searches where user_id = ? order by searched_at desc", String.class, admin);
        assertEquals(20, searches.size());
        assertEquals("q25", searches.get(0));
        assertEquals("q6", searches.get(19));

        Map<String, Object> cart = jdbc.queryForMap(
                "select * from cart_items where user_id = ? and product_id = ?", admin, shirt);
        assertEquals("Red", cart.get("color"));
        assertEquals("M", cart.get("size"));
        assertEquals(2, cart.get("quantity"));
        assertEquals("", jdbc.queryForObject(
                "select color from cart_items where product_id = ?", String.class, lamp));

        assertEquals(1, jdbc.queryForObject(
                "select count(*) from product_comments where legacy_id = '-Ncm1' and body = 'Nice shirt'", Integer.class));
    }

    @Test
    void ratingsUpdateProductAverages() throws Exception {
        importer.run(fixture());
        long shirt = id("products", "-Nprod1");
        assertEquals(5, jdbc.queryForObject("select stars from product_ratings where product_id = ? and user_id = ?",
                Integer.class, shirt, id("users", "uidAdmin")));
        assertEquals(2, jdbc.queryForObject("select stars from product_ratings where product_id = ? and user_id = ?",
                Integer.class, shirt, id("users", "uidSeller")));
        Map<String, Object> row = jdbc.queryForMap("select avg_rating, rating_count from products where id = ?", shirt);
        assertEquals(new BigDecimal("3.50"), row.get("avg_rating"));
        assertEquals(2, row.get("rating_count"));
        assertEquals(0, BigDecimal.ZERO.compareTo(jdbc.queryForObject(
                "select avg_rating from products where legacy_id = '-Nprod3'", BigDecimal.class)));
    }

    @Test
    void adminEmailBecomesAdmin() throws Exception {
        importer.run(fixture());
        assertEquals("ADMIN", jdbc.queryForObject("select role from users where legacy_id = 'uidAdmin'", String.class));
        assertEquals("boss@x.com", jdbc.queryForObject("select email from users where legacy_id = 'uidAdmin'", String.class));
        assertEquals("USER", jdbc.queryForObject("select role from users where legacy_id = 'uidSeller'", String.class));
    }

    @Test
    void passwordsAreNeverImported(CapturedOutput output, @TempDir Path dir) throws Exception {
        int code = new ImportRunner(importer, null).importFile(fixture(), dir);
        assertEquals(0, code);
        assertEquals(3, count("users where legacy_id is not null"));
        assertEquals(0, count("users where legacy_id is not null and password_hash is not null"));
        assertEquals(0, count("device_tokens"));
        // every column of every users row, as text (what PostgreSQL's u::text gave)
        List<String> columns = jdbc.queryForList("select column_name from information_schema.columns "
                + "where table_schema = database() and table_name = 'users' order by ordinal_position", String.class);
        assertTrue(columns.containsAll(List.of("legacy_id", "name", "email", "password_hash", "phone")), columns.toString());
        String everything = jdbc.queryForList("select concat_ws('|', "
                + columns.stream().map(c -> "`" + c + "`").collect(Collectors.joining(", "))
                + ") from users", String.class).toString();
        assertFalse(everything.contains(FIXTURE_PASSWORD));
        assertFalse(output.getAll().contains(FIXTURE_PASSWORD));
        assertFalse(Files.readString(dir.resolve("import-report.txt")).contains(FIXTURE_PASSWORD));
    }

    @Test
    void badRecordsAreSkippedWithReasons() throws Exception {
        ImportReport report = importer.run(fixture());
        Map<String, String> skips = report.skipped().stream()
                .collect(Collectors.toMap(ImportReport.Skip::path, ImportReport.Skip::reason, (a, b) -> a + "; " + b));

        // sam@shop.com already belongs to the imported uidSeller; taken@x.com (no legacy_id) is claimed, not skipped
        assertEquals("email already used", skips.get("User/uidTwin"));
        assertNull(skips.get("User/uidTaken"));
        assertFalse(skips.getOrDefault("User/uidNoEmail", "").isBlank());
        assertEquals("parent category -NparGone not found", skips.get("children/-NchOrphan"));
        assertEquals("user uidGhost not found", skips.get("product/-NprodNoSeller"));
        assertFalse(skips.getOrDefault("product/-NprodNegative", "").isBlank());
        assertFalse(skips.getOrDefault("Rate/-Nprod2/uidAdmin", "").isBlank());
        assertFalse(skips.getOrDefault("product/-Nprod4/colors", "").isBlank());
        assertEquals("user uidGhost not found", skips.get("commentsProduct/-Nprod2/-Ncm3"));
        assertEquals("product -NprodGone not found", skips.get("Favorite/uidSeller/-NprodGone"));
        // a database error (duplicate trademark name) rolls back only its own record
        assertTrue(skips.getOrDefault("Trademark/-NtmDuplicate", "").contains("Duplicate entry"), skips.toString());
        assertEquals(10, report.skipped().stream().filter(s -> isCatalog(s.path())).count(), skips.toString());

        // the good rows around them are still there
        assertEquals("Existing", jdbc.queryForObject("select name from users where email = 'taken@x.com'", String.class));
        assertEquals("uidTaken", jdbc.queryForObject("select legacy_id from users where email = 'taken@x.com'", String.class));
        assertEquals(1, count("users where lower(email) = 'sam@shop.com'"));
        assertEquals("Sam Seller", jdbc.queryForObject("select name from users where legacy_id = 'uidSeller'", String.class));
        assertEquals(1, count("products where legacy_id = '-Nprod4'"));
        assertEquals(0, count("product_colors c join products p on p.id = c.product_id where p.legacy_id = '-Nprod4'"));
        assertEquals(1, count("product_ratings r join products p on p.id = r.product_id where p.legacy_id = '-Nprod2'"));
        assertEquals(4, report.imported().get("products"));
        assertEquals(3, report.imported().get("users"));
    }

    @Test
    void existingAccountWithoutLegacyIdIsClaimed(@TempDir Path dir) throws Exception {
        // the account was made in the new app: it has a password, a name and a blank phone
        jdbc.update("update users set password_hash = 'kept-hash', phone = '  ' where email = 'taken@x.com'");
        long existing = jdbc.queryForObject("select id from users where email = 'taken@x.com'", Long.class);
        jdbc.update("insert into users (name, email) values ('Boss Here', 'boss@x.com')");
        Path file = dir.resolve("export.json");
        Files.writeString(file, """
                {"User": {"uidTaken": {"name": "Old Name", "email": " TAKEN@x.com ", "phone": "0199",
                                       "address": "Alex", "image": "https://x/t.png", "date": 1650000200000},
                          "uidAdmin": {"name": "Boss", "email": "Boss@X.com"}},
                 "parents": {"-Np": {"name": "P"}},
                 "children": {"-Nc": {"name": "C", "PushIdParents": "-Np"}},
                 "product": {"-Nmine": {"productName": "Mine", "price": 5, "adminId": "uidTaken", "childCategoryId": "-Nc"}},
                 "Favorite": {"uidTaken": {"-Nmine": {"id": "-Nmine"}}}}
                """);

        ImportReport report = importer.run(file);

        assertEquals(List.of(), report.skipped());
        assertEquals(2, report.imported().get("users"));
        assertEquals(2, count("users"));
        // an admin email still makes the claimed account ADMIN
        assertEquals("ADMIN", jdbc.queryForObject("select role from users where legacy_id = 'uidAdmin'", String.class));
        assertEquals("Boss Here", jdbc.queryForObject("select name from users where legacy_id = 'uidAdmin'", String.class));
        Map<String, Object> row = jdbc.queryForMap("select * from users where id = ?", existing);
        assertEquals("uidTaken", row.get("legacy_id"));
        assertEquals("kept-hash", row.get("password_hash"));
        assertEquals("Existing", row.get("name"), "a name the user set is kept");
        assertEquals("0199", row.get("phone"), "a blank phone is filled");
        assertEquals("Alex", row.get("address"));
        assertEquals("https://x/t.png", row.get("image_url"));
        assertEquals("USER", row.get("role"));
        assertEquals(existing, jdbc.queryForObject("select seller_id from products where legacy_id = '-Nmine'", Long.class));
        assertEquals(1, count("favorites where user_id = " + existing));
    }

    @Test
    void secondRunKeepsCounts() throws Exception {
        importer.run(fixture());
        List<String> tables = List.of("users", "parent_categories", "child_categories", "trademarks", "advertisements",
                "products", "product_images", "product_colors", "product_sizes", "product_ratings",
                "product_comments", "favorites", "recent_searches", "cart_items");
        Map<String, Integer> first = tables.stream().collect(Collectors.toMap(t -> t, this::count));
        long shirt = id("products", "-Nprod1");
        importer.run(fixture());
        assertEquals(first, tables.stream().collect(Collectors.toMap(t -> t, this::count)));
        assertEquals(shirt, id("products", "-Nprod1"));
    }

    @Test
    void exitCodes(@TempDir Path dir) throws Exception {
        ImportRunner runner = new ImportRunner(importer, null);
        assertEquals(1, runner.importFile(dir.resolve("missing.json"), dir));
        Path broken = dir.resolve("broken.json");
        Files.writeString(broken, "{\"User\": {");
        assertEquals(1, runner.importFile(broken, dir));
        assertFalse(Files.exists(dir.resolve("import-report.txt")));

        assertEquals(0, runner.importFile(fixture(), dir));
        String lines = Files.readString(dir.resolve("import-report.txt"));
        assertTrue(lines.contains("product/-NprodNoSeller"), lines);
        assertTrue(lines.contains("user uidGhost not found"), lines);
        assertEquals(10, lines.lines().filter(CatalogImportTest::isCatalog).count(), lines);
    }

    @Test
    void databaseDownIsExit1WithAReport(CapturedOutput output, @TempDir Path dir) throws Exception {
        DataSource down = new AbstractDataSource() {
            @Override
            public Connection getConnection() throws SQLException {
                throw new SQLException("database is down");
            }

            @Override
            public Connection getConnection(String username, String password) throws SQLException {
                return getConnection();
            }
        };
        FirebaseImporter broken = new FirebaseImporter(new JdbcTemplate(down), catalog, social);

        assertEquals(1, new ImportRunner(broken, null).importFile(fixture(), dir));
        String report = Files.readString(dir.resolve("import-report.txt"));
        assertTrue(report.contains("database is down"), report);
        assertTrue(output.getAll().contains("The import stopped"), output.getAll());
    }

    /** Skips of the catalog part of the fixture; the social part adds its own. */
    static boolean isCatalog(String pathOrLine) {
        return List.of("User/", "parents/", "children/", "Trademark/", "Advertisement/", "product/", "Rate/",
                "commentsProduct/", "Favorite/", "recentSearch/", "Cart/").stream().anyMatch(pathOrLine::startsWith);
    }
}
