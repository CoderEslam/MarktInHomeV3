package com.doubleclick.marktinhome.dev;

import com.doubleclick.marktinhome.catalog.*;
import com.doubleclick.marktinhome.user.Role;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import com.doubleclick.marktinhome.common.Timestamps;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Fills an empty dev database with demo accounts and a small catalog. */
@Component
@Profile("dev & !import")
@Order(1)
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);
    private static final String PASSWORD = "password123";

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final ParentCategoryRepository parents;
    private final ChildCategoryRepository children;
    private final TrademarkRepository trademarks;
    private final AdvertisementRepository ads;
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final ProductColorRepository colors;
    private final ProductSizeRepository sizes;
    private final TransactionTemplate tx;

    public DevDataSeeder(UserRepository users, PasswordEncoder encoder, ParentCategoryRepository parents,
                         ChildCategoryRepository children, TrademarkRepository trademarks,
                         AdvertisementRepository ads, ProductRepository products, ProductImageRepository images,
                         ProductColorRepository colors, ProductSizeRepository sizes, TransactionTemplate tx) {
        this.users = users;
        this.encoder = encoder;
        this.parents = parents;
        this.children = children;
        this.trademarks = trademarks;
        this.ads = ads;
        this.products = products;
        this.images = images;
        this.colors = colors;
        this.sizes = sizes;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        tx.executeWithoutResult(s -> seed());
    }

    private void seed() {
        User admin = user("Admin", "admin@marktinhome.local", Role.ADMIN);
        User seller = user("Seller", "seller@marktinhome.local", Role.USER);
        user("Buyer", "buyer@marktinhome.local", Role.USER);

        String[] parentNames = {"Electronics", "Fashion", "Home"};
        String[][] childNames = {
                {"Phones", "Laptops", "Audio"},
                {"Shoes", "Shirts", "Bags"},
                {"Kitchen", "Furniture", "Decor"}};
        List<ChildCategory> allChildren = new ArrayList<>();
        for (int i = 0; i < parentNames.length; i++) {
            ParentCategory p = new ParentCategory();
            p.setName(parentNames[i]);
            p.setSortOrder(i + 1);
            p.setImageUrl("https://picsum.photos/seed/parent" + i + "/300/300");
            p = parents.save(p);
            for (String name : childNames[i]) {
                ChildCategory c = new ChildCategory();
                c.setParentId(p.getId());
                c.setName(name);
                c.setImageUrl("https://picsum.photos/seed/child-" + name + "/300/300");
                allChildren.add(children.save(c));
            }
        }

        List<Trademark> marks = new ArrayList<>();
        for (String name : new String[]{"Acme", "Nova", "Zenith"}) {
            Trademark t = new Trademark();
            t.setName(name);
            t.setImageUrl("https://picsum.photos/seed/brand-" + name + "/200/200");
            marks.add(trademarks.save(t));
        }

        String[] adTexts = {"Summer sale up to 40% off", "New arrivals every week", "Free delivery on big orders"};
        for (int i = 0; i < adTexts.length; i++) {
            Advertisement a = new Advertisement();
            a.setText(adTexts[i]);
            a.setImageUrl("https://picsum.photos/seed/ad" + i + "/800/300");
            a.setCreatedBy(admin.getId());
            ads.save(a);
        }

        int[] discounts = {0, 10, 20, 30, 40, 15};
        for (int n = 1; n <= 24; n++) {
            ChildCategory child = allChildren.get((n - 1) % allChildren.size());
            int discount = discounts[n % discounts.length];
            BigDecimal original = BigDecimal.valueOf(10L + n * 7L).setScale(2, RoundingMode.HALF_UP);
            Product p = new Product();
            p.setSellerId((n % 2 == 1 ? seller : admin).getId());
            p.setChildCategoryId(child.getId());
            p.setTrademarkId(marks.get(n % marks.size()).getId());
            p.setName(child.getName() + " item " + n);
            p.setDescriptionHtml("<p>A great <b>" + child.getName().toLowerCase() + "</b> pick, item " + n + ".</p>");
            // lastPrice is the original price; price is what the buyer pays after the discount.
            p.setLastPrice(original);
            p.setPrice(original.multiply(BigDecimal.valueOf(100 - discount))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
            p.setDiscount(BigDecimal.valueOf(discount));
            p.setCondition(n % 5 == 0 ? "USED" : "NEW");
            p.setKeywords(child.getName().toLowerCase() + " demo");
            p.setCreatedAt(Timestamps.now().minusSeconds(24 - n));
            p = products.save(p);
            for (int k = 0; k < 3; k++) {
                images.save(new ProductImage(p.getId(), "https://picsum.photos/seed/mih" + n + "-" + k + "/600/600", k));
            }
            colors.save(new ProductColor(p.getId(), "Black", "#000000", 0));
            colors.save(new ProductColor(p.getId(), "Blue", "#1E40AF", 1));
            String[] labels = {"S", "M", "L"};
            for (int k = 0; k < labels.length; k++) {
                sizes.save(new ProductSize(p.getId(), labels[k], k));
            }
        }
        log.info("Dev data seeded. Logins (password {}): admin@marktinhome.local, seller@marktinhome.local, "
                + "buyer@marktinhome.local", PASSWORD);
    }

    private User user(String name, String email, Role role) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setPasswordHash(encoder.encode(PASSWORD));
        return users.save(u);
    }
}
