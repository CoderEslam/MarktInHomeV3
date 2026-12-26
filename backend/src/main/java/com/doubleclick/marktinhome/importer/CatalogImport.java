package com.doubleclick.marktinhome.importer;

import com.doubleclick.marktinhome.catalog.HtmlCleaner;
import com.doubleclick.marktinhome.catalog.SellerProductService;
import com.doubleclick.marktinhome.importer.FirebaseImporter.Lookups;
import com.doubleclick.marktinhome.importer.ImportSteps.SkipRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import static com.doubleclick.marktinhome.importer.ImportSteps.forEach;
import static com.doubleclick.marktinhome.importer.ImportSteps.require;
import static com.doubleclick.marktinhome.importer.LegacyValues.*;

/**
 * Users and the catalog: users, parents, children, trademarks, ads, products (with images, colours and sizes),
 * ratings, product comments, favorites, recent searches and cart lines, in that order.
 * The old {@code password} and {@code token} fields of a user are never read.
 */
@Component
public class CatalogImport {

    static final BigDecimal MAX_PRICE = new BigDecimal("9999999999.99");
    static final int RECENT_SEARCH_KEEP = 20;

    private final JdbcTemplate jdbc;
    private final ImportSteps steps;
    private final Set<String> adminEmails;

    public CatalogImport(JdbcTemplate jdbc, ImportSteps steps, @Value("${app.admin-emails:}") String adminEmails) {
        this.jdbc = jdbc;
        this.steps = steps;
        this.adminEmails = Arrays.stream(adminEmails.split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT)).filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    public void run(JsonNode root, ImportReport report, Lookups ids) {
        users(root.get("User"), report, ids);
        Map<String, Long> parents = parents(root.get("parents"), report);
        children(root.get("children"), report, ids, parents);
        trademarks(root.get("Trademark"), report);
        ads(root.get("Advertisement"), report);
        products(root.get("product"), report, ids);
        ratings(root.get("Rate"), report, ids);
        productComments(root.get("commentsProduct"), report, ids);
        favorites(root.get("Favorite"), report, ids);
        recentSearches(root.get("recentSearch"), report, ids);
        cart(root.get("Cart"), report, ids);
    }

    // ---- users -------------------------------------------------------------------------------------------------

    private void users(JsonNode node, ImportReport report, Lookups ids) {
        // lower(email) → the legacy_id that owns it ("" for a row without one)
        Map<String, String> emailOwner = new HashMap<>();
        jdbc.query("SELECT lower(email), coalesce(legacy_id, '') FROM users",
                rs -> {
                    emailOwner.put(rs.getString(1), rs.getString(2));
                });
        steps.step(() -> forEach(node, (uid, u) -> steps.record(report, "User/" + uid, () -> {
            String email = text(u, "email");
            if (email == null) {
                throw new SkipRecord("email missing");
            }
            email = email.toLowerCase(Locale.ROOT);
            String owner = emailOwner.get(email);
            boolean claim = "".equals(owner) && !ids.users.containsKey(uid);
            if (owner != null && !owner.equals(uid) && !claim) {
                throw new SkipRecord("email already used");
            }
            String name = text(u, "name");
            if (name == null) {
                int at = email.indexOf('@');
                name = at > 0 ? email.substring(0, at) : email;
            }
            String role = adminEmails.contains(email) ? "ADMIN" : "USER";
            if (claim) {
                // an account made in the new app with this email and no legacy_id: it becomes this old user, keeping
                // its password and everything it set; only blank profile fields are filled from the export
                Long id = jdbc.queryForObject("""
                        UPDATE users SET legacy_id = ?,
                            name = coalesce(nullif(trim(name), ''), ?),
                            phone = coalesce(nullif(trim(phone), ''), ?),
                            address = coalesce(nullif(trim(address), ''), ?),
                            image_url = coalesce(nullif(trim(image_url), ''), ?),
                            role = CASE WHEN ? = 'ADMIN' THEN 'ADMIN' ELSE role END
                        WHERE lower(email) = ? AND legacy_id IS NULL
                        RETURNING id""", Long.class,
                        uid, cut(name, 255), cut(text(u, "phone"), 64), cut(text(u, "address"), 512),
                        cut(text(u, "image"), 1024), role, email);
                report.count("users", 1);
                emailOwner.put(email, uid);
                ids.users.put(uid, id);
                return;
            }
            Long id = jdbc.queryForObject("""
                    INSERT INTO users (legacy_id, name, email, phone, address, image_url, role, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, coalesce(CAST(? AS timestamptz), now()))
                    ON CONFLICT (legacy_id) DO UPDATE SET name = excluded.name, email = excluded.email,
                        phone = excluded.phone, address = excluded.address, image_url = excluded.image_url,
                        role = CASE WHEN users.role = 'ADMIN' THEN 'ADMIN' ELSE excluded.role END
                    RETURNING id""", Long.class,
                    uid, cut(name, 255), cut(email, 320), cut(text(u, "phone"), 64), cut(text(u, "address"), 512),
                    cut(text(u, "image"), 1024), role, time(u.get("date")));
            report.count("users", 1);
            emailOwner.put(email, uid);
            ids.users.put(uid, id);
        })));
    }

    // ---- categories, trademarks, ads ---------------------------------------------------------------------------

    private Map<String, Long> parents(JsonNode node, ImportReport report) {
        Map<String, Long> parents = Lookups.load(jdbc, "parent_categories");
        steps.step(() -> forEach(node, (key, p) -> steps.record(report, "parents/" + key, () -> {
            String name = requireName(p, "name");
            Long id = jdbc.queryForObject("""
                    INSERT INTO parent_categories (legacy_id, name, image_url, sort_order) VALUES (?, ?, ?, ?)
                    ON CONFLICT (legacy_id) DO UPDATE SET name = excluded.name, image_url = excluded.image_url,
                        sort_order = excluded.sort_order
                    RETURNING id""", Long.class, key, name, cut(text(p, "image"), 1024), sortOrder(text(p, "order")));
            report.count("parent_categories", 1);
            parents.put(key, id);
        })));
        return parents;
    }

    private static int sortOrder(String order) {
        try {
            return order == null ? 0 : Integer.parseInt(order);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void children(JsonNode node, ImportReport report, Lookups ids, Map<String, Long> parents) {
        steps.step(() -> forEach(node, (key, c) -> steps.record(report, "children/" + key, () -> {
            long parentId = require(parents, "parent category", text(c, "PushIdParents"));
            String name = requireName(c, "name");
            Long id = jdbc.queryForObject("""
                    INSERT INTO child_categories (legacy_id, parent_id, name, image_url) VALUES (?, ?, ?, ?)
                    ON CONFLICT (legacy_id) DO UPDATE SET parent_id = excluded.parent_id, name = excluded.name,
                        image_url = excluded.image_url
                    RETURNING id""", Long.class, key, parentId, name, cut(text(c, "image"), 1024));
            report.count("child_categories", 1);
            ids.children.put(key, id);
        })));
    }

    private void trademarks(JsonNode node, ImportReport report) {
        steps.step(() -> forEach(node, (key, t) -> steps.record(report, "Trademark/" + key, () -> {
            String name = requireName(t, "name");
            jdbc.update("""
                    INSERT INTO trademarks (legacy_id, name, image_url) VALUES (?, ?, ?)
                    ON CONFLICT (legacy_id) DO UPDATE SET name = excluded.name, image_url = excluded.image_url""",
                    key, name, cut(text(t, "image"), 1024));
            report.count("trademarks", 1);
        })));
    }

    private void ads(JsonNode node, ImportReport report) {
        steps.step(() -> forEach(node, (key, a) -> steps.record(report, "Advertisement/" + key, () -> {
            jdbc.update("""
                    INSERT INTO advertisements (legacy_id, text, image_url) VALUES (?, ?, ?)
                    ON CONFLICT (legacy_id) DO UPDATE SET text = excluded.text, image_url = excluded.image_url""",
                    key, text(a, "text"), cut(text(a, "image"), 1024));
            report.count("advertisements", 1);
        })));
    }

    private static String requireName(JsonNode record, String field) {
        String name = text(record, field);
        if (name == null) {
            throw new SkipRecord("name missing");
        }
        return cut(name, 255);
    }

    // ---- products ----------------------------------------------------------------------------------------------

    private void products(JsonNode node, ImportReport report, Lookups ids) {
        Map<String, Long> trademarkByName = new HashMap<>();
        jdbc.query("SELECT id, lower(name) FROM trademarks ORDER BY id",
                rs -> {
                    trademarkByName.putIfAbsent(rs.getString(2), rs.getLong(1));
                });
        steps.step(() -> forEach(node, (key, p) -> steps.record(report, "product/" + key, () ->
                product(key, p, report, ids, trademarkByName))));
    }

    private void product(String key, JsonNode p, ImportReport report, Lookups ids, Map<String, Long> trademarkByName) {
        long sellerId = require(ids.users, "user", text(p, "adminId"));
        long childId = require(ids.children, "child category", text(p, "childCategoryId"));
        String name = text(p, "productName");
        if (name == null) {
            throw new SkipRecord("product name missing");
        }
        BigDecimal rawPrice = number(p, "price");
        if (rawPrice == null) {
            throw new SkipRecord("price missing");
        }
        BigDecimal price = rawPrice.setScale(2, RoundingMode.HALF_UP);
        if (price.signum() < 0 || price.compareTo(MAX_PRICE) > 0) {
            throw new SkipRecord("price " + rawPrice.toPlainString() + " is out of range");
        }
        BigDecimal rawLast = number(p, "lastPrice");
        BigDecimal last = rawLast == null ? price : rawLast.setScale(2, RoundingMode.HALF_UP);
        if (last.compareTo(price) < 0 || last.compareTo(MAX_PRICE) > 0) {
            last = price;
        }
        String keywords = String.join(" ", parseList(text(p, "keywords")));
        String tradeMark = text(p, "tradeMark");
        Long trademarkId = tradeMark == null ? null : trademarkByName.get(tradeMark.toLowerCase(Locale.ROOT));
        String condition = "used".equalsIgnoreCase(text(p, "type")) ? "USED" : "NEW";
        OffsetDateTime created = time(p.get("date"));

        Long id = jdbc.queryForObject("""
                INSERT INTO products (legacy_id, seller_id, child_category_id, trademark_id, name, description_html,
                    price, last_price, discount, condition, keywords, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                    coalesce(CAST(? AS timestamptz), now()), coalesce(CAST(? AS timestamptz), now()))
                ON CONFLICT (legacy_id) DO UPDATE SET seller_id = excluded.seller_id,
                    child_category_id = excluded.child_category_id, trademark_id = excluded.trademark_id,
                    name = excluded.name, description_html = excluded.description_html, price = excluded.price,
                    last_price = excluded.last_price, discount = excluded.discount, condition = excluded.condition,
                    keywords = excluded.keywords
                RETURNING id""", Long.class,
                key, sellerId, childId, trademarkId, cut(name, 255), HtmlCleaner.clean(text(p, "description")),
                price, last, SellerProductService.discount(price, last), condition,
                keywords.isEmpty() ? null : keywords, created, created);
        report.count("products", 1);

        // images
        List<String> images = text(p, "images") != null ? parseList(text(p, "images"))
                : Optional.ofNullable(text(p, "Image")).map(List::of).orElse(List.of());
        jdbc.update("DELETE FROM product_images WHERE product_id = ?", id);
        List<Object[]> imageRows = new ArrayList<>();
        for (int i = 0; i < images.size(); i++) {
            imageRows.add(new Object[]{id, images.get(i), i});
        }
        jdbc.batchUpdate("INSERT INTO product_images (product_id, url, position) VALUES (?, ?, ?)", imageRows);
        report.count("product_images", imageRows.size());

        // sizes
        List<String> sizes = parseList(text(p, "sizes"));
        jdbc.update("DELETE FROM product_sizes WHERE product_id = ?", id);
        List<Object[]> sizeRows = new ArrayList<>();
        for (int i = 0; i < sizes.size(); i++) {
            sizeRows.add(new Object[]{id, cut(sizes.get(i), 64), i});
        }
        jdbc.batchUpdate("INSERT INTO product_sizes (product_id, label, position) VALUES (?, ?, ?)", sizeRows);
        report.count("product_sizes", sizeRows.size());

        // colours: a value that isn't a list of ARGB numbers drops the colours, not the product
        jdbc.update("DELETE FROM product_colors WHERE product_id = ?", id);
        List<Object[]> colorRows = colorRows(id, text(p, "colors"), parseList(text(p, "colorsName")));
        if (colorRows == null) {
            report.skip("product/" + key + "/colors", "colors is not a list of colours");
        } else {
            jdbc.batchUpdate("INSERT INTO product_colors (product_id, name, hex, position) VALUES (?, ?, ?, ?)",
                    colorRows);
            report.count("product_colors", colorRows.size());
        }
        ids.products.put(key, id);
    }

    /** The colour rows, or null when {@code colors} isn't a list of numbers. */
    private static List<Object[]> colorRows(long productId, String colors, List<String> names) {
        List<Object[]> rows = new ArrayList<>();
        List<String> values = parseList(colors);
        for (int i = 0; i < values.size(); i++) {
            long argb;
            try {
                argb = Long.parseLong(values.get(i));
            } catch (NumberFormatException e) {
                return null;
            }
            String hex = colorHex(argb);
            String name = i < names.size() ? names.get(i) : hex;
            rows.add(new Object[]{productId, cut(name, 64), hex, i});
        }
        return rows;
    }

    // ---- ratings and comments ----------------------------------------------------------------------------------

    private void ratings(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> {
            forEach(node, (productKey, byUser) -> forEach(byUser, (uid, value) ->
                    steps.record(report, "Rate/" + productKey + "/" + uid, () -> {
                        long productId = require(ids.products, "product", productKey);
                        long userId = require(ids.users, "user", uid);
                        BigDecimal n = number(value);
                        if (n == null) {
                            throw new SkipRecord("rating " + text(value) + " is not a number");
                        }
                        int stars = n.max(BigDecimal.ONE).min(BigDecimal.valueOf(5))
                                .setScale(0, RoundingMode.HALF_UP).intValueExact();
                        jdbc.update("""
                                INSERT INTO product_ratings (product_id, user_id, stars) VALUES (?, ?, ?)
                                ON CONFLICT (product_id, user_id) DO UPDATE SET stars = excluded.stars""",
                                productId, userId, stars);
                        report.count("product_ratings", 1);
                    })));
            jdbc.update("""
                    UPDATE products p SET
                        avg_rating = coalesce((SELECT round(avg(r.stars), 2) FROM product_ratings r
                                               WHERE r.product_id = p.id), 0),
                        rating_count = (SELECT count(*) FROM product_ratings r WHERE r.product_id = p.id)
                    WHERE p.legacy_id IS NOT NULL""");
        });
    }

    private void productComments(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(node, (productKey, comments) -> forEach(comments, (commentKey, c) ->
                steps.record(report, "commentsProduct/" + productKey + "/" + commentKey, () -> {
                    long productId = require(ids.products, "product", productKey);
                    long userId = require(ids.users, "user", text(c, "userId"));
                    String body = text(c, "comment");
                    if (body == null) {
                        throw new SkipRecord("comment is empty");
                    }
                    jdbc.update("""
                            INSERT INTO product_comments (legacy_id, product_id, user_id, body, created_at)
                            VALUES (?, ?, ?, ?, coalesce(CAST(? AS timestamptz), now()))
                            ON CONFLICT (legacy_id) DO UPDATE SET product_id = excluded.product_id,
                                user_id = excluded.user_id, body = excluded.body""",
                            commentKey, productId, userId, body, time(c.get("date")));
                    report.count("product_comments", 1);
                }))));
    }

    // ---- favorites, recent searches, cart ----------------------------------------------------------------------

    private void favorites(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(node, (uid, byProduct) -> forEach(byProduct, (productKey, f) ->
                steps.record(report, "Favorite/" + uid + "/" + productKey, () -> {
                    long userId = require(ids.users, "user", uid);
                    long productId = require(ids.products, "product", productKey);
                    int n = jdbc.update("INSERT INTO favorites (user_id, product_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                            userId, productId);
                    report.count("favorites", n);
                }))));
    }

    private void recentSearches(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(node, (uid, s) -> steps.record(report, "recentSearch/" + uid, () -> {
            long userId = require(ids.users, "user", uid);
            String raw = text(s, "recentSearch");
            List<String> terms = new ArrayList<>();
            for (String term : raw == null ? new String[0] : raw.split(",")) {
                if (!term.isBlank()) {
                    terms.add(cut(term.trim(), 255));
                }
            }
            List<String> kept = terms.subList(Math.max(0, terms.size() - RECENT_SEARCH_KEEP), terms.size());
            OffsetDateTime newest = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
            List<Object[]> rows = new ArrayList<>();
            for (int i = 0; i < kept.size(); i++) {
                rows.add(new Object[]{userId, kept.get(i), newest.minusSeconds(kept.size() - 1 - i)});
            }
            jdbc.update("DELETE FROM recent_searches WHERE user_id = ?", userId);
            jdbc.batchUpdate("INSERT INTO recent_searches (user_id, query, searched_at) VALUES (?, ?, ?)", rows);
            report.count("recent_searches", rows.size());
        })));
    }

    private void cart(JsonNode node, ImportReport report, Lookups ids) {
        steps.step(() -> forEach(node, (uid, lines) -> forEach(lines, (key, c) ->
                steps.record(report, "Cart/" + uid + "/" + key, () -> {
                    long userId = require(ids.users, "user", uid);
                    long productId = require(ids.products, "product", text(c, "productId"));
                    BigDecimal q = number(c, "quantity");
                    int quantity = q == null ? 1 : q.max(BigDecimal.ONE).setScale(0, RoundingMode.HALF_UP).intValueExact();
                    String color = Objects.requireNonNullElse(cut(text(c, "toggleItemColor"), 64), "");
                    String size = Objects.requireNonNullElse(cut(text(c, "toggleItemSize"), 64), "");
                    jdbc.update("""
                            INSERT INTO cart_items (user_id, product_id, quantity, color, size) VALUES (?, ?, ?, ?, ?)
                            ON CONFLICT (user_id, product_id, color, size) DO UPDATE SET quantity = excluded.quantity""",
                            userId, productId, quantity, color, size);
                    report.count("cart_items", 1);
                }))));
    }
}
