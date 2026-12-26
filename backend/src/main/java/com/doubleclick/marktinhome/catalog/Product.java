package com.doubleclick.marktinhome.catalog;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "legacy_id")
    private String legacyId;
    @Column(name = "seller_id")
    private Long sellerId;
    @Column(name = "child_category_id")
    private Long childCategoryId;
    @Column(name = "trademark_id")
    private Long trademarkId;
    private String name;
    @Column(name = "description_html")
    private String descriptionHtml;
    private BigDecimal price;
    @Column(name = "last_price")
    private BigDecimal lastPrice;
    private BigDecimal discount = BigDecimal.ZERO;
    @Column(name = "product_condition")
    private String condition = "NEW";
    private String keywords;
    @Column(name = "avg_rating")
    private BigDecimal avgRating = BigDecimal.ZERO;
    @Column(name = "rating_count")
    private int ratingCount;
    @Column(name = "created_at")
    private Instant createdAt = com.doubleclick.marktinhome.common.Timestamps.now();
    @Column(name = "updated_at")
    private Instant updatedAt = com.doubleclick.marktinhome.common.Timestamps.now();

    @Column(name = "deleted_at")
    private Instant deletedAt;

    public Long getId() { return id; }
    public String getLegacyId() { return legacyId; }
    public void setLegacyId(String legacyId) { this.legacyId = legacyId; }
    public Long getSellerId() { return sellerId; }
    public void setSellerId(Long sellerId) { this.sellerId = sellerId; }
    public Long getChildCategoryId() { return childCategoryId; }
    public void setChildCategoryId(Long childCategoryId) { this.childCategoryId = childCategoryId; }
    public Long getTrademarkId() { return trademarkId; }
    public void setTrademarkId(Long trademarkId) { this.trademarkId = trademarkId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescriptionHtml() { return descriptionHtml; }
    public void setDescriptionHtml(String descriptionHtml) { this.descriptionHtml = descriptionHtml; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public BigDecimal getLastPrice() { return lastPrice; }
    public void setLastPrice(BigDecimal lastPrice) { this.lastPrice = lastPrice; }
    public BigDecimal getDiscount() { return discount; }
    public void setDiscount(BigDecimal discount) { this.discount = discount; }
    public String getCondition() { return condition; }
    public void setCondition(String condition) { this.condition = condition; }
    public String getKeywords() { return keywords; }
    public void setKeywords(String keywords) { this.keywords = keywords; }
    public BigDecimal getAvgRating() { return avgRating; }
    public void setAvgRating(BigDecimal avgRating) { this.avgRating = avgRating; }
    public int getRatingCount() { return ratingCount; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
