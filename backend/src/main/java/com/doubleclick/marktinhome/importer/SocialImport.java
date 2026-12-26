package com.doubleclick.marktinhome.importer;

import com.doubleclick.marktinhome.importer.FirebaseImporter.Lookups;
import com.doubleclick.marktinhome.importer.ImportSteps.SkipRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.doubleclick.marktinhome.importer.ImportSteps.forEach;
import static com.doubleclick.marktinhome.importer.ImportSteps.lastInsertId;
import static com.doubleclick.marktinhome.importer.ImportSteps.require;
import static com.doubleclick.marktinhome.importer.ImportSteps.upsertId;
import static com.doubleclick.marktinhome.importer.ImportSteps.utc;
import static com.doubleclick.marktinhome.importer.LegacyValues.*;

/**
 * Orders, chat and groups: orders, recent orders, chats (conversations, messages and reads), stories (skipped),
 * groups, posts (with media), reactions, group comments, replies and comment likes, in that order.
 * Runs after {@link CatalogImport}, whose users and products it looks up.
 */
@Component
public class SocialImport {

    /** The old app marked a deleted text message by appending this to it. */
    static final String DELETED_MARKER = "  @$@this@message@deleted";
    /** A decimal number with a fractional part, as in {@code geo:30.0444,31.2357}. */
    private static final Pattern DECIMAL = Pattern.compile("-?\\d+\\.\\d+");
    /** The same shape {@code ChatService} accepts for a LOCATION body. */
    private static final Pattern LAT_LNG =
            Pattern.compile("(-?\\d{1,3}(?:\\.\\d{1,15})?)\\s*,\\s*(-?\\d{1,3}(?:\\.\\d{1,15})?)");
    private static final Map<String, String> REACTIONS = Map.of(
            "like", "LIKE", "love", "LOVE", "smile", "HAHA", "wow", "WOW", "sad", "SAD", "angry", "ANGRY");
    private static final Map<String, String> MEDIA_MESSAGES = Map.of(
            "image", "IMAGE", "video", "VIDEO", "voice", "VOICE", "file", "FILE");

    private final JdbcTemplate jdbc;
    private final ImportSteps steps;

    public SocialImport(JdbcTemplate jdbc, ImportSteps steps) {
        this.jdbc = jdbc;
        this.steps = steps;
    }

    public void run(JsonNode root, ImportReport report, Lookups ids) {
        orders(root.get("Orders"), root.get("RecentOrder"), report, ids);
        chats(root.get("chats"), report, ids);
        stories(root.get("Stories"), report);
        groups(root.get("Groups"), report, ids);
        posts(root.get("Groups"), report, ids);
        reactions(root.get("Likes"), report, ids);
        groupComments(root.get("commentsGroup"), report, ids);
        replies(root.get("ReplyOnComments"), report, ids);
        commentLikes(root.get("LikesOnComments"), report, ids);
    }

    // ---- orders ------------------------------------------------------------------------------------------------

    private void orders(JsonNode pending, JsonNode recent, ImportReport report, Lookups ids) {
        steps.step(() -> {
            forEach(pending, (sellerUid, bySeller) -> forEach(bySeller, (key, o) ->
                    steps.record(report, "Orders/" + sellerUid + "/" + key, () ->
                            order(key, o, sellerUid, false, report, ids))));
            forEach(recent, (key, o) -> steps.record(report, "RecentOrder/" + key, () ->
                    order(key, o, text(o, "sellerId"), true, report, ids)));
        });
    }

    /** One old order line as an order with one item; an accepted ({@code RecentOrder}) one is decided when made. */
    private void order(String key, JsonNode o, String sellerUid, boolean accepted, ImportReport report, Lookups ids) {
        long sellerId = require(ids.users, "user", sellerUid);
        long buyerId = require(ids.users, "user", text(o, "buyerId"));
        String productKey = text(o, "productId");
        long productId = require(ids.products, "product", productKey);
        Map<String, Object> product = jdbc.queryForMap("SELECT seller_id, price FROM products WHERE id = ?", productId);
        if (((Number) product.get("seller_id")).longValue() != sellerId) {
            throw new SkipRecord("product " + productKey + " is not sold by " + sellerUid);
        }
        BigDecimal unitPrice = (BigDecimal) product.get("price");
        BigDecimal q = number(o, "quantity");
        int quantity = q == null ? 1 : q.max(BigDecimal.ONE).setScale(0, RoundingMode.HALF_UP).intValueExact();
        String recipient = accepted ? null : text(o, "name");
        if (recipient == null) {
            recipient = jdbc.queryForObject("SELECT name FROM users WHERE id = ?", String.class, buyerId);
        }
        double[] at = latLng(text(o, "locationUri"));
        OffsetDateTime created = time(o.get("date"));

        long id = upsertId(jdbc, """
                INSERT INTO orders (legacy_id, buyer_id, seller_id, status, recipient_name, phone, alt_phone, address,
                    latitude, longitude, total, created_at, decided_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, coalesce(?, UTC_TIMESTAMP(6)),
                    CASE WHEN ? THEN coalesce(?, UTC_TIMESTAMP(6)) END)
                ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id), buyer_id = VALUES(buyer_id),
                    seller_id = VALUES(seller_id), recipient_name = VALUES(recipient_name), phone = VALUES(phone),
                    alt_phone = VALUES(alt_phone), address = VALUES(address), latitude = VALUES(latitude),
                    longitude = VALUES(longitude), total = VALUES(total)""",
                key, buyerId, sellerId, accepted ? "ACCEPTED" : "PENDING", cut(recipient, 255),
                Objects.requireNonNullElse(cut(text(o, "phone"), 64), ""), cut(text(o, "anotherPhone"), 64),
                Objects.requireNonNullElse(cut(text(o, "address"), 512), ""),
                at == null ? null : at[0], at == null ? null : at[1],
                unitPrice.multiply(BigDecimal.valueOf(quantity)), utc(created), accepted, utc(created));
        report.count("orders", 1);

        jdbc.update("DELETE FROM order_items WHERE order_id = ?", id);
        jdbc.update("""
                INSERT INTO order_items (order_id, product_id, quantity, unit_price, color, size)
                VALUES (?, ?, ?, ?, ?, ?)""",
                id, productId, quantity, unitPrice,
                Objects.requireNonNullElse(cut(text(o, "toggleItemColor"), 64), ""),
                Objects.requireNonNullElse(cut(text(o, "toggleItemSize"), 64), ""));
        report.count("order_items", 1);
    }

    /** The first two decimal numbers in {@code uri} as {latitude, longitude}, or null when missing or out of range. */
    static double[] latLng(String uri) {
        if (uri == null) {
            return null;
        }
        Matcher m = DECIMAL.matcher(uri);
        double[] found = new double[2];
        int n = 0;
        while (n < 2 && m.find()) {
            found[n++] = Double.parseDouble(m.group());
        }
        if (n < 2 || Math.abs(found[0]) > 90 || Math.abs(found[1]) > 180) {
            return null;
        }
        return found;
    }

    // ---- chats -------------------------------------------------------------------------------------------------

    private record ChatMessage(String key, String path, JsonNode node, OffsetDateTime at) {
    }

    private record Content(String type, String body, String mediaUrl, boolean deleted) {
    }

    /**
     * Every message is stored under both users ({@code chats/a/b} and {@code chats/b/a}): both sides are collected,
     * deduplicated by key and imported oldest first, then each conversation's time and both reads are set.
     * The old "delete for me" marked only the deleter's copy, so a message is deleted only when every copy of it
     * carries the marker; otherwise the unmarked copy is imported.
     */
    private void chats(JsonNode node, ImportReport report, Lookups ids) {
        Map<String, ChatMessage> byKey = new LinkedHashMap<>();
        forEach(node, (a, byOther) -> forEach(byOther, (b, messages) -> forEach(messages, (key, m) -> {
            ChatMessage copy = new ChatMessage(key, "chats/" + a + "/" + b + "/" + key, m, time(m.get("date")));
            ChatMessage seen = byKey.putIfAbsent(key, copy);
            if (seen != null && deletedMarker(seen.node()) && !deletedMarker(m)) {
                byKey.put(key, copy);
            }
        })));
        List<ChatMessage> ordered = new ArrayList<>(byKey.values());
        ordered.sort(Comparator.comparing(ChatMessage::at, Comparator.nullsLast(Comparator.<OffsetDateTime>naturalOrder()))
                .thenComparing(ChatMessage::key));

        Map<String, Long> conversations = new HashMap<>();   // "userA:userB" → conversation id
        Map<Long, String> touched = new LinkedHashMap<>();   // conversation id → report path
        steps.step(() -> {
            for (ChatMessage cm : ordered) {
                steps.record(report, cm.path(), () -> message(cm, report, ids, conversations, touched));
            }
            touched.forEach((conversationId, path) ->
                    steps.record(report, path, () -> finishConversation(conversationId, report)));
        });
    }

    private void message(ChatMessage cm, ImportReport report, Lookups ids,
                         Map<String, Long> conversations, Map<Long, String> touched) {
        JsonNode m = cm.node();
        long senderId = require(ids.users, "user", text(m, "sender"));
        long receiverId = require(ids.users, "user", text(m, "receiver"));
        if (senderId == receiverId) {
            throw new SkipRecord("sender and receiver are the same user");
        }
        Content content = content(m);
        long userA = Math.min(senderId, receiverId);
        long userB = Math.max(senderId, receiverId);
        String pair = userA + ":" + userB;
        Long conversationId = conversations.get(pair);
        boolean first = conversationId == null;
        if (first) {
            // get or create: the id of the pair's conversation, new or existing
            conversationId = upsertId(jdbc, """
                    INSERT INTO conversations (user_a_id, user_b_id) VALUES (?, ?)
                    ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id)""", userA, userB);
            report.count("conversations", 1);
        }
        jdbc.update("""
                INSERT INTO messages (legacy_id, conversation_id, sender_id, type, body, media_url, deleted_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?, CASE WHEN ? THEN coalesce(?, UTC_TIMESTAMP(6)) END,
                    coalesce(?, UTC_TIMESTAMP(6)))
                ON DUPLICATE KEY UPDATE conversation_id = VALUES(conversation_id),
                    sender_id = VALUES(sender_id), type = VALUES(type), body = VALUES(body),
                    media_url = VALUES(media_url), deleted_at = coalesce(deleted_at, VALUES(deleted_at))""",
                cm.key(), conversationId, senderId, content.type(), content.body(), content.mediaUrl(),
                content.deleted(), utc(cm.at()), utc(cm.at()));
        report.count("messages", 1);
        if (first) {
            conversations.put(pair, conversationId);
            touched.putIfAbsent(conversationId, cm.path().substring(0, cm.path().lastIndexOf('/')));
        }
    }

    private static boolean deletedMarker(JsonNode m) {
        JsonNode value = m.get("message");
        return value != null && value.isString() && value.stringValue().endsWith(DELETED_MARKER);
    }

    /** The old message as the new type, body and media URL (see the plan's chat message mapping). */
    private static Content content(JsonNode m) {
        String type = text(m, "type");
        JsonNode value = m.get("message");
        String raw = value != null && value.isString() ? value.stringValue() : text(value);
        String kind = type == null ? "" : type.toLowerCase(Locale.ROOT);
        if (kind.equals("text")) {
            boolean deleted = raw != null && raw.endsWith(DELETED_MARKER);
            String body = deleted ? raw.substring(0, raw.length() - DELETED_MARKER.length()).strip()
                    : raw == null ? null : raw.strip();
            if (body != null && body.isEmpty()) {
                body = null;
            }
            if (body == null && !deleted) {
                throw new SkipRecord("message is empty");
            }
            return new Content("TEXT", body, null, deleted);
        }
        if (MEDIA_MESSAGES.containsKey(kind)) {
            String url = text(value);
            if (url == null) {
                throw new SkipRecord("message is empty");
            }
            return new Content(MEDIA_MESSAGES.get(kind), null, url, false);
        }
        if (kind.equals("location")) {
            String v = raw == null ? "" : raw.strip();
            v = v.startsWith("[") ? v.substring(1) : v;
            v = v.endsWith("]") ? v.substring(0, v.length() - 1) : v;
            Matcher latLng = LAT_LNG.matcher(v.strip());
            if (!latLng.matches() || Math.abs(Double.parseDouble(latLng.group(1))) > 90
                    || Math.abs(Double.parseDouble(latLng.group(2))) > 180) {
                throw new SkipRecord("location " + (raw == null ? "(missing)" : raw.strip())
                        + " is not \"latitude,longitude\"");
            }
            return new Content("LOCATION", latLng.group(1) + "," + latLng.group(2), null, false);
        }
        if (kind.equals("contact")) {
            int newline = raw == null ? -1 : raw.indexOf('\n');
            String name = newline < 0 ? "" : raw.substring(0, newline).strip();
            String phone = newline < 0 ? "" : raw.substring(newline + 1).strip();
            if (name.isEmpty() || phone.isEmpty()) {
                throw new SkipRecord("contact is not a name and a phone on two lines");
            }
            Map<String, String> contact = new LinkedHashMap<>();
            contact.put("name", cut(name, 100));
            contact.put("phone", cut(phone, 30));
            return new Content("CONTACT", JsonMapper.shared().writeValueAsString(contact), null, false);
        }
        throw new SkipRecord("message type " + (type == null ? "(missing)" : type) + " is not supported");
    }

    /** The conversation's newest message time, and both users' reads at the newest imported message. */
    private void finishConversation(long conversationId, ImportReport report) {
        jdbc.update("""
                UPDATE conversations SET last_message_at = (SELECT max(created_at) FROM messages WHERE conversation_id = ?)
                WHERE id = ?""", conversationId, conversationId);
        // Both users' reads, forward only: GREATEST is NULL when either side is NULL, so fall back to the other.
        jdbc.update("""
                INSERT INTO conversation_reads (conversation_id, user_id, last_read_message_id)
                SELECT u.conversation_id, u.user_id,
                    (SELECT max(m.id) FROM messages m WHERE m.conversation_id = u.conversation_id
                                                        AND m.legacy_id IS NOT NULL)
                FROM (SELECT id AS conversation_id, user_a_id AS user_id FROM conversations WHERE id = ?
                      UNION ALL
                      SELECT id, user_b_id FROM conversations WHERE id = ?) u
                ON DUPLICATE KEY UPDATE last_read_message_id = coalesce(
                    greatest(last_read_message_id, VALUES(last_read_message_id)),
                    last_read_message_id, VALUES(last_read_message_id))""",
                conversationId, conversationId);
        // The statement writes (inserts or updates) one row per user of the conversation. Its update count can't
        // say so (found rows: 1 per insert, 1 or 2 per update), so the count is the conversation's read rows.
        Integer reads = jdbc.queryForObject(
                "SELECT count(*) FROM conversation_reads WHERE conversation_id = ?", Integer.class, conversationId);
        report.count("conversation_reads", reads);
    }

    // ---- stories -----------------------------------------------------------------------------------------------

    /** Stories lasted 24 hours, so every old one has expired: each is reported, none is imported. */
    private void stories(JsonNode node, ImportReport report) {
        forEach(node, (uid, stories) -> forEach(stories, (key, s) ->
                report.skip("Stories/" + uid + "/" + key, "story expired")));
    }

    // ---- groups and posts --------------------------------------------------------------------------------------

    private void groups(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(node, (key, g) -> steps.record(report, "Groups/" + key, () -> {
            long ownerId = require(ids.users, "user", text(g, "createdBy"));
            String name = text(g, "name");
            if (name == null) {
                throw new SkipRecord("name missing");
            }
            long id = upsertId(jdbc, """
                    INSERT INTO community_groups (legacy_id, owner_id, name, details, image_url, cover_url, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, coalesce(?, UTC_TIMESTAMP(6)))
                    ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id), owner_id = VALUES(owner_id), name = VALUES(name),
                        details = VALUES(details), image_url = VALUES(image_url), cover_url = VALUES(cover_url)""",
                    key, ownerId, cut(name, 255), text(g, "details"), cut(text(g, "image"), 1024),
                    cut(text(g, "cover"), 1024), utc(time(g.get("time"))));
            report.count("groups", 1);
            ids.groups.put(key, id);
        })));
    }

    private void posts(JsonNode groups, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(groups, (groupKey, g) -> forEach(g.get("Posts"), (postKey, p) ->
                steps.record(report, "Groups/" + groupKey + "/Posts/" + postKey, () ->
                        post(groupKey, postKey, p, report, ids)))));
    }

    /** A post and its media: {@code meme} is a list string for an image post and one raw URL for a video post. */
    private void post(String groupKey, String postKey, JsonNode p, ImportReport report, Lookups ids) {
        long groupId = require(ids.groups, "group", groupKey);
        long authorId = require(ids.users, "user", text(p, "adminId"));
        String body = text(p, "text");
        String type = text(p, "type");
        String mediaType = "video".equalsIgnoreCase(type) ? "VIDEO" : "IMAGE";
        List<String> urls = "video".equalsIgnoreCase(type)
                ? Optional.ofNullable(text(p, "meme")).map(List::of).orElse(List.of())
                : "image".equalsIgnoreCase(type) ? parseList(text(p, "meme")) : List.of();
        if (body == null && urls.isEmpty()) {
            throw new SkipRecord("post is empty");
        }
        OffsetDateTime created = time(p.get("time"));
        long id = upsertId(jdbc, """
                INSERT INTO posts (legacy_id, group_id, author_id, body, created_at, updated_at)
                VALUES (?, ?, ?, ?, coalesce(?, UTC_TIMESTAMP(6)), coalesce(?, UTC_TIMESTAMP(6)))
                ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id), group_id = VALUES(group_id),
                    author_id = VALUES(author_id), body = VALUES(body)""",
                postKey, groupId, authorId, body, utc(created), utc(created));
        report.count("posts", 1);

        jdbc.update("DELETE FROM post_media WHERE post_id = ?", id);
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < urls.size(); i++) {
            rows.add(new Object[]{id, urls.get(i), mediaType, i});
        }
        jdbc.batchUpdate("INSERT INTO post_media (post_id, url, type, position) VALUES (?, ?, ?, ?)", rows);
        report.count("post_media", rows.size());
        ids.posts.put(postKey, id);
    }

    // ---- reactions, comments, replies, comment likes -----------------------------------------------------------

    private void reactions(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(node, (postKey, byUser) -> forEach(byUser, (uid, v) ->
                steps.record(report, "Likes/" + postKey + "/" + uid, () -> {
                    long postId = require(ids.posts, "post", postKey);
                    long userId = require(ids.users, "user", uid);
                    String value = text(v);
                    String reaction = value == null ? null : REACTIONS.get(value.toLowerCase(Locale.ROOT));
                    if (reaction == null) {
                        throw new SkipRecord("reaction " + (value == null ? "(missing)" : value) + " is not supported");
                    }
                    // insert if absent (an existing reaction is kept); the count is the rows inserted
                    int n = jdbc.update("""
                            INSERT INTO post_reactions (post_id, user_id, reaction) SELECT ?, ?, ? FROM DUAL
                            WHERE NOT EXISTS (SELECT 1 FROM post_reactions WHERE post_id = ? AND user_id = ?)""",
                            postId, userId, reaction, postId, userId);
                    report.count("post_reactions", n);
                }))));
    }

    private void groupComments(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(node, (groupKey, byPost) -> forEach(byPost, (postKey, comments) ->
                forEach(comments, (commentKey, c) -> steps.record(report,
                        "commentsGroup/" + groupKey + "/" + postKey + "/" + commentKey, () -> {
                            long postId = require(ids.posts, "post", postKey);
                            long userId = require(ids.users, "user", text(c, "userId"));
                            String body = text(c, "comment");
                            if (body == null) {
                                throw new SkipRecord("comment is empty");
                            }
                            long id = comment(commentKey, postId, userId, null, body, time(c.get("time")));
                            report.count("post_comments", 1);
                            ids.postComments.put(commentKey, id);
                        })))));
    }

    /** A reply is a comment on its parent's post, with {@code parent_comment_id} set to the parent. */
    private void replies(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(node, (groupKey, byComment) -> forEach(byComment, (commentKey, replies) ->
                forEach(replies, (replyKey, r) -> steps.record(report,
                        "ReplyOnComments/" + groupKey + "/" + commentKey + "/" + replyKey, () -> {
                            long parentId = require(ids.postComments, "comment", commentKey);
                            long userId = require(ids.users, "user", text(r, "userId"));
                            String body = text(r, "replyComment");
                            if (body == null) {
                                throw new SkipRecord("reply is empty");
                            }
                            // threads are one level deep (as CommentService enforces): never reply to a reply
                            Map<String, Object> parent = jdbc.queryForMap(
                                    "SELECT post_id, parent_comment_id FROM post_comments WHERE id = ?", parentId);
                            if (parent.get("parent_comment_id") != null) {
                                throw new SkipRecord("comment " + commentKey + " is a reply");
                            }
                            long postId = ((Number) parent.get("post_id")).longValue();
                            long id = comment(replyKey, postId, userId, parentId, body, time(r.get("time")));
                            report.count("post_comments", 1);
                            ids.postComments.put(replyKey, id);
                        })))));
    }

    /**
     * Upserts a comment ({@code parentId} null) or a reply. Comments and replies share {@code legacy_id}, so a key
     * already used by the other kind, or by a reply to another parent, is a skip: it never turns a comment into a
     * reply, a reply into a comment, or a row into its own parent.
     */
    private long comment(String legacyId, long postId, long userId, Long parentId, String body, OffsetDateTime at) {
        // The row holding this key, locked; MariaDB has no conditional ON DUPLICATE KEY UPDATE ... WHERE.
        List<Map<String, Object>> existing = jdbc.queryForList(
                "SELECT id, parent_comment_id FROM post_comments WHERE legacy_id = ? FOR UPDATE", legacyId);
        if (existing.isEmpty()) {
            jdbc.update("""
                    INSERT INTO post_comments (legacy_id, post_id, user_id, parent_comment_id, body, created_at)
                    VALUES (?, ?, ?, ?, ?, coalesce(?, UTC_TIMESTAMP(6)))""",
                    legacyId, postId, userId, parentId, body, utc(at));
            return lastInsertId(jdbc);
        }
        long id = ((Number) existing.get(0).get("id")).longValue();
        Number parent = (Number) existing.get(0).get("parent_comment_id");
        if (!Objects.equals(parent == null ? null : parent.longValue(), parentId)) {
            throw new SkipRecord("key " + legacyId + " is already used by another "
                    + (parentId == null ? "reply" : "comment or reply"));
        }
        jdbc.update("UPDATE post_comments SET post_id = ?, user_id = ?, body = ? WHERE id = ?",
                postId, userId, body, id);
        return id;
    }

    private void commentLikes(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(node, (commentKey, byUser) -> forEach(byUser, (uid, v) ->
                steps.record(report, "LikesOnComments/" + commentKey + "/" + uid, () -> {
                    long commentId = require(ids.postComments, "comment", commentKey);
                    long userId = require(ids.users, "user", uid);
                    if (!"true".equalsIgnoreCase(text(v))) {
                        throw new SkipRecord("comment like " + text(v) + " is not true");
                    }
                    // insert if absent; the count is the rows inserted
                    int n = jdbc.update("""
                            INSERT INTO comment_likes (comment_id, user_id) SELECT ?, ? FROM DUAL
                            WHERE NOT EXISTS (SELECT 1 FROM comment_likes WHERE comment_id = ? AND user_id = ?)""",
                            commentId, userId, commentId, userId);
                    report.count("comment_likes", n);
                }))));
    }
}
