package com.doubleclick.marktinhome.importer;

import com.doubleclick.marktinhome.support.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class SocialImportTest extends ApiTestBase {

    static final String PENDING = "uidAdmin:-Nprod1:1650001000000";
    static final String MISMATCH = "uidAdmin:-Nprod3:1650001100000";
    static final String RECENT = "uidSeller:-Nprod2:1650001200000";
    static final String CLUB = "uidSeller:1650003000000";
    static final String POST1 = "-Npost1:1650003100000";
    static final String POST2 = "-Npost2:1650003200000";

    @Autowired JdbcTemplate jdbc;
    @Autowired FirebaseImporter importer;

    private int count(String tableAndWhere) {
        return jdbc.queryForObject("select count(*) from " + tableAndWhere, Integer.class);
    }

    private long id(String table, String legacyId) {
        return jdbc.queryForObject("select id from " + table + " where legacy_id = ?", Long.class, legacyId);
    }

    private long millis(String table, String column, String legacyId) {
        // the column holds UTC: milliseconds since 1970-01-01 00:00 (zone-independent, unlike unix_timestamp)
        return jdbc.queryForObject("select timestampdiff(microsecond, '1970-01-01 00:00:00', " + column
                + ") div 1000 from " + table + " where legacy_id = ?", Long.class, legacyId);
    }

    private static Map<String, String> skips(ImportReport report) {
        return report.skipped().stream()
                .collect(Collectors.toMap(ImportReport.Skip::path, ImportReport.Skip::reason, (a, b) -> a + "; " + b));
    }

    @Test
    void importsOrders() throws Exception {
        ImportReport report = importer.run(CatalogImportTest.fixture());
        long admin = id("users", "uidAdmin");
        long seller = id("users", "uidSeller");

        Map<String, Object> pending = jdbc.queryForMap("select * from orders where legacy_id = ?", PENDING);
        assertEquals("PENDING", pending.get("status"));
        assertEquals(30.0444, (Double) pending.get("latitude"), 1e-9);
        assertEquals(31.2357, (Double) pending.get("longitude"), 1e-9);
        assertEquals(0, new BigDecimal("300.00").compareTo((BigDecimal) pending.get("total")));
        assertEquals("Boss Home", pending.get("recipient_name"));
        assertEquals("0100", pending.get("phone"));
        assertEquals("0111", pending.get("alt_phone"));
        assertEquals("Giza street", pending.get("address"));
        assertEquals(admin, ((Number) pending.get("buyer_id")).longValue());
        assertEquals(seller, ((Number) pending.get("seller_id")).longValue());
        assertNull(pending.get("decided_at"));
        assertEquals(1650001000000L, millis("orders", "created_at", PENDING));
        Map<String, Object> item = jdbc.queryForMap("select * from order_items where order_id = ?", pending.get("id"));
        assertEquals(id("products", "-Nprod1"), ((Number) item.get("product_id")).longValue());
        assertEquals(3, item.get("quantity"));
        assertEquals(0, new BigDecimal("100.00").compareTo((BigDecimal) item.get("unit_price")));
        assertEquals("Red", item.get("color"));
        assertEquals("M", item.get("size"));

        Map<String, Object> recent = jdbc.queryForMap("select * from orders where legacy_id = ?", RECENT);
        assertEquals("ACCEPTED", recent.get("status"));
        assertEquals(1650001200000L, millis("orders", "decided_at", RECENT));
        assertEquals(1650001200000L, millis("orders", "created_at", RECENT));
        assertEquals("Boss", recent.get("recipient_name"));
        assertEquals("", recent.get("address"));
        assertNull(recent.get("latitude"), "200.5 is not a latitude");
        assertNull(recent.get("longitude"));
        assertEquals(0, new BigDecimal("161.00").compareTo((BigDecimal) recent.get("total")));
        assertEquals(1, count("order_items where order_id = " + recent.get("id")));

        assertEquals(0, count("orders where legacy_id = '" + MISMATCH + "'"));
        assertEquals("product -Nprod3 is not sold by uidSeller", skips(report).get("Orders/uidSeller/" + MISMATCH));
        assertEquals(2, count("orders"));
        assertEquals(2, count("order_items"));
    }

    @Test
    void importsChatsOnce() throws Exception {
        importer.run(CatalogImportTest.fixture());
        long admin = id("users", "uidAdmin");
        long seller = id("users", "uidSeller");

        assertEquals(1, count("conversations"));
        Map<String, Object> conv = jdbc.queryForMap("select * from conversations");
        assertEquals(Math.min(admin, seller), ((Number) conv.get("user_a_id")).longValue());
        assertEquals(Math.max(admin, seller), ((Number) conv.get("user_b_id")).longValue());

        // 9 good messages, each stored once although both mirror sides hold them; -Nm9 is only on one side
        assertEquals(10, count("messages"));
        assertEquals(10, count("messages where conversation_id = " + conv.get("id")));

        Map<String, String> rows = jdbc.queryForList(
                        "select legacy_id, concat(type, '|', coalesce(body, '-'), '|', coalesce(media_url, '-'), "
                                + "'|', if(deleted_at is not null, 'true', 'false')) as v from messages")
                .stream().collect(Collectors.toMap(r -> (String) r.get("legacy_id"), r -> (String) r.get("v")));
        assertEquals("TEXT|Hello|-|false", rows.get("-Nm1"));
        assertEquals("IMAGE|-|https://x/img.png|false", rows.get("-Nm2"));
        assertEquals("VIDEO|-|https://x/clip.mp4|false", rows.get("-Nm3"));
        assertEquals("VOICE|-|https://x/voice.m4a|false", rows.get("-Nm4"));
        assertEquals("FILE|-|https://x/doc.pdf|false", rows.get("-Nm5"));
        assertEquals("LOCATION|30.05,31.23|-|false", rows.get("-Nm6"));
        assertEquals("CONTACT|{\"name\":\"Ali\",\"phone\":\"0123\"}|-|false", rows.get("-Nm7"));
        assertEquals("TEXT|Oops|-|true", rows.get("-Nm8"));
        assertEquals("TEXT|Bye|-|false", rows.get("-Nm9"));
        // "delete for me" marked only the first-seen side: the other side's copy wins, so it is not deleted
        assertEquals("TEXT|Only I deleted this|-|false", rows.get("-Nm10"));
        assertFalse(rows.containsKey("-NmBadLoc"));

        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "select deleted_at = created_at from messages where legacy_id = '-Nm8'", Boolean.class));
        assertEquals(seller, jdbc.queryForObject("select sender_id from messages where legacy_id = '-Nm1'", Long.class));
        assertEquals(admin, jdbc.queryForObject("select sender_id from messages where legacy_id = '-Nm2'", Long.class));
        assertEquals(1650002000000L, millis("messages", "created_at", "-Nm1"));

        assertEquals(Boolean.TRUE, jdbc.queryForObject("select c.last_message_at = m.created_at from conversations c, "
                + "messages m where m.legacy_id = '-Nm9'", Boolean.class));
        long newest = id("messages", "-Nm9");
        assertEquals(List.of(newest, newest), jdbc.queryForList(
                "select last_read_message_id from conversation_reads order by user_id", Long.class));
        assertEquals(List.of(Math.min(admin, seller), Math.max(admin, seller)), jdbc.queryForList(
                "select user_id from conversation_reads order by user_id", Long.class));
    }

    @Test
    void storiesAreReportedNotImported() throws Exception {
        ImportReport report = importer.run(CatalogImportTest.fixture());
        Map<String, String> skips = skips(report);
        assertEquals("story expired", skips.get("Stories/uidSeller/-Ns1"));
        assertEquals("story expired", skips.get("Stories/uidSeller/-Ns2"));
        assertEquals(2, report.skipsByReason().get("story expired"));
        assertEquals(0, count("stories"));
    }

    @Test
    void importsGroups() throws Exception {
        importer.run(CatalogImportTest.fixture());
        long admin = id("users", "uidAdmin");
        long seller = id("users", "uidSeller");

        assertEquals(2, count("community_groups"));
        Map<String, Object> club = jdbc.queryForMap("select * from community_groups where legacy_id = ?", CLUB);
        assertEquals("Sellers Club", club.get("name"));
        assertEquals("Deals every day", club.get("details"));
        assertEquals("https://x/group.png", club.get("image_url"));
        assertEquals("https://x/cover.png", club.get("cover_url"));
        assertEquals(seller, ((Number) club.get("owner_id")).longValue());
        assertEquals(1650003000000L, millis("community_groups", "created_at", CLUB));
        assertEquals(admin, jdbc.queryForObject(
                "select owner_id from community_groups where legacy_id = 'uidAdmin:1650003300000'", Long.class));

        assertEquals(2, count("posts"));
        long post1 = id("posts", POST1);
        long post2 = id("posts", POST2);
        assertEquals(1650003100000L, millis("posts", "created_at", POST1));
        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "select min(updated_at = created_at) = 1 from posts", Boolean.class));
        Map<String, Object> p1 = jdbc.queryForMap("select * from posts where id = ?", post1);
        assertEquals("New stock", p1.get("body"));
        assertEquals(seller, ((Number) p1.get("author_id")).longValue());
        assertEquals(((Number) club.get("id")).longValue(), ((Number) p1.get("group_id")).longValue());
        assertEquals(admin, jdbc.queryForObject("select author_id from posts where id = ?", Long.class, post2));

        assertEquals(List.of("IMAGE https://x/p1.png", "IMAGE https://x/p2.png"), jdbc.queryForList(
                "select concat(type, ' ', url) from post_media where post_id = ? order by position", String.class, post1));
        assertEquals(List.of("VIDEO https://x/v.mp4"), jdbc.queryForList(
                "select concat(type, ' ', url) from post_media where post_id = ?", String.class, post2));

        assertEquals("HAHA", jdbc.queryForObject(
                "select reaction from post_reactions where post_id = ? and user_id = ?", String.class, post1, admin));
        assertEquals("LOVE", jdbc.queryForObject(
                "select reaction from post_reactions where post_id = ? and user_id = ?", String.class, post1, seller));
        assertEquals(2, count("post_reactions"));

        assertEquals(3, count("post_comments"));
        long comment = id("post_comments", "-Ngc1");
        Map<String, Object> reply = jdbc.queryForMap("select * from post_comments where legacy_id = '-Nrep1'");
        assertEquals("Agreed", reply.get("body"));
        assertEquals(comment, ((Number) reply.get("parent_comment_id")).longValue());
        assertEquals(post1, ((Number) reply.get("post_id")).longValue());
        assertEquals(seller, ((Number) reply.get("user_id")).longValue());
        assertEquals(1650003800000L, millis("post_comments", "created_at", "-Nrep1"));
        assertNull(jdbc.queryForObject(
                "select parent_comment_id from post_comments where legacy_id = '-Ngc1'", Long.class));

        assertEquals(2, count("comment_likes"));
        assertEquals(1, count("comment_likes where comment_id = " + comment + " and user_id = " + seller));
        assertEquals(1, count("comment_likes where comment_id = " + reply.get("id") + " and user_id = " + admin));
    }

    @Test
    void danglingSocialRecordsAreSkipped() throws Exception {
        ImportReport report = importer.run(CatalogImportTest.fixture());
        Map<String, String> skips = skips(report);

        assertEquals("user uidGhost not found", skips.get("Groups/uidGhost:1650003400000"));
        assertEquals("group uidGhost:1650003400000 not found",
                skips.get("Groups/uidGhost:1650003400000/Posts/-NpostOrphan:1650003500000"));
        assertEquals("reaction Laugh is not supported", skips.get("Likes/" + POST2 + "/uidSeller"));
        assertEquals("location [north,south] is not \"latitude,longitude\"",
                skips.get("chats/uidSeller/uidAdmin/-NmBadLoc"));
        assertEquals("product -Nprod3 is not sold by uidSeller", skips.get("Orders/uidSeller/" + MISMATCH));
        List<ImportReport.Skip> social = report.skipped().stream()
                .filter(s -> !CatalogImportTest.isCatalog(s.path())).toList();
        assertEquals(7, social.size(), social.toString());

        // the rest of the social part still imported
        assertEquals(0, count("posts where legacy_id = '-NpostOrphan:1650003500000'"));
        assertEquals(2, count("posts"));
        assertEquals(10, count("messages"));
        assertEquals(2, report.imported().get("posts"));
        assertEquals(10, report.imported().get("messages"));
    }

    @Test
    void repliesStayOneLevelDeep(@TempDir Path dir) throws Exception {
        importer.run(CatalogImportTest.fixture());
        long comment = id("post_comments", "-Ngc1");
        int before = count("post_comments");

        // a second file whose keys resolve through the rows the fixture already imported
        Path file = dir.resolve("more.json");
        Files.writeString(file, """
                {"commentsGroup": {"%1$s": {"%2$s": {
                    "-Nrep1": {"comment": "Comment reusing a reply key", "time": 1650003970000, "userId": "uidAdmin"}}}},
                 "ReplyOnComments": {"%1$s": {
                    "-Nrep1": {"-NrepDeep": {"replyComment": "Reply to a reply", "time": 1650003900000, "userId": "uidAdmin"}},
                    "-Ngc1": {
                        "-Ngc2": {"replyComment": "Reply reusing a comment key", "time": 1650003950000, "userId": "uidAdmin"},
                        "-Ngc1": {"replyComment": "Reply reusing its parent's key", "time": 1650003960000, "userId": "uidAdmin"}}}}}
                """.formatted(CLUB, POST1));
        ImportReport report = importer.run(file);
        Map<String, String> skips = skips(report);

        assertEquals("comment -Nrep1 is a reply", skips.get("ReplyOnComments/" + CLUB + "/-Nrep1/-NrepDeep"));
        assertEquals("key -Ngc2 is already used by another comment or reply",
                skips.get("ReplyOnComments/" + CLUB + "/-Ngc1/-Ngc2"));
        assertEquals("key -Ngc1 is already used by another comment or reply",
                skips.get("ReplyOnComments/" + CLUB + "/-Ngc1/-Ngc1"));
        assertEquals("key -Nrep1 is already used by another reply",
                skips.get("commentsGroup/" + CLUB + "/" + POST1 + "/-Nrep1"));
        assertEquals(4, report.skipped().size(), report.skipped().toString());

        // nothing changed: the comments stay top-level, the reply keeps its parent, no reply to a reply exists
        assertEquals(before, count("post_comments"));
        Map<String, Object> gc2 = jdbc.queryForMap("select * from post_comments where legacy_id = '-Ngc2'");
        assertNull(gc2.get("parent_comment_id"));
        assertEquals("Thanks", gc2.get("body"));
        assertNull(jdbc.queryForObject(
                "select parent_comment_id from post_comments where legacy_id = '-Ngc1'", Long.class));
        Map<String, Object> reply = jdbc.queryForMap("select * from post_comments where legacy_id = '-Nrep1'");
        assertEquals(comment, ((Number) reply.get("parent_comment_id")).longValue());
        assertEquals("Agreed", reply.get("body"));
        assertEquals(0, count("post_comments c join post_comments p on p.id = c.parent_comment_id "
                + "where p.parent_comment_id is not null"));
    }

    @Test
    void aRecordFailingAfterItsFirstWriteIsRolledBack(@TempDir Path dir) throws Exception {
        // the post row is written first, then its media insert fails (URL longer than 1024 characters)
        String longUrl = "https://x/" + "a".repeat(1100) + ".png";
        Path file = dir.resolve("export.json");
        Files.writeString(file, """
                {"User": {"u1": {"name": "Ann", "email": "ann@x.com"}},
                 "Groups": {"u1:1": {"name": "G", "createdBy": "u1", "Posts": {
                    "-Nlong:2": {"adminId": "u1", "time": -2000, "text": "long", "type": "image", "meme": "[%s]"},
                    "-Nok:3": {"adminId": "u1", "time": -3000, "text": "ok", "type": "image", "meme": "[https://x/ok.png]"}
                 }}}}""".formatted(longUrl));

        ImportReport report = importer.run(file);

        assertEquals(0, count("posts where legacy_id = '-Nlong:2'"), "the post row written before the failure is gone");
        assertEquals(1, count("posts"));
        assertEquals(1, count("post_media"));
        String reason = skips(report).get("Groups/u1:1/Posts/-Nlong:2");
        assertNotNull(reason, report.skipped().toString());
        assertTrue(reason.contains("Data too long"), reason);
        assertEquals(1, report.imported().get("posts"));
        assertEquals(1, report.imported().get("post_media"));
    }
}
