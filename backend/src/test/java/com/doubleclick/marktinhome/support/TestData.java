package com.doubleclick.marktinhome.support;

import com.doubleclick.marktinhome.catalog.*;
import com.doubleclick.marktinhome.group.Group;
import com.doubleclick.marktinhome.group.GroupRepository;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/** Inserts catalog fixtures through the repositories. */
@Component
public class TestData {

    @Autowired UserRepository users;
    @Autowired ParentCategoryRepository parents;
    @Autowired ChildCategoryRepository children;
    @Autowired TrademarkRepository trademarks;
    @Autowired AdvertisementRepository ads;
    @Autowired ProductRepository products;
    @Autowired ProductImageRepository images;
    @Autowired ProductColorRepository colors;
    @Autowired ProductSizeRepository sizes;
    @Autowired GroupRepository groups;

    public User user(String email) {
        User u = new User();
        u.setName("Seller " + email);
        u.setEmail(email);
        return users.save(u);
    }

    public ParentCategory parent(String name, int sortOrder) {
        ParentCategory p = new ParentCategory();
        p.setName(name);
        p.setSortOrder(sortOrder);
        return parents.save(p);
    }

    public ChildCategory child(ParentCategory parent, String name) {
        ChildCategory c = new ChildCategory();
        c.setParentId(parent.getId());
        c.setName(name);
        return children.save(c);
    }

    public Trademark trademark(String name) {
        Trademark t = new Trademark();
        t.setName(name);
        return trademarks.save(t);
    }

    public Advertisement ad(String text) {
        Advertisement a = new Advertisement();
        a.setText(text);
        a.setImageUrl("https://picsum.photos/seed/ad/600/300");
        return ads.save(a);
    }

    /** Product with one image. originalPrice becomes lastPrice; price = original minus discount percent. */
    public Product product(User seller, ChildCategory child, String name, String originalPrice, int discount) {
        Product p = new Product();
        p.setSellerId(seller.getId());
        p.setChildCategoryId(child.getId());
        p.setName(name);
        p.setDescriptionHtml("<p>" + name + "</p>");
        BigDecimal original = new BigDecimal(originalPrice).setScale(2, RoundingMode.HALF_UP);
        p.setLastPrice(original);
        p.setPrice(original.multiply(BigDecimal.valueOf(100 - discount)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        p.setDiscount(BigDecimal.valueOf(discount));
        p.setCreatedAt(Instant.now());
        p = products.save(p);
        images.save(new ProductImage(p.getId(), "https://picsum.photos/seed/" + p.getId() + "/600/600", 0));
        return p;
    }

    public Product product(User seller, ChildCategory child, String name) {
        return product(seller, child, name, "10.00", 0);
    }

    public Product withLegacyId(Product p, String legacyId) {
        p.setLegacyId(legacyId);
        return products.save(p);
    }

    public void colorAndSize(Product p, String colorName, String hex, String size) {
        colors.save(new ProductColor(p.getId(), colorName, hex, 0));
        sizes.save(new ProductSize(p.getId(), size, 0));
    }

    public Group group(User owner, String name) {
        return groups.save(new Group(owner.getId(), name, "About " + name, null, null, Instant.now()));
    }
}
