package com.doubleclick.marktinhome.catalog;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;

@Entity
@Table(name = "product_ratings")
@IdClass(ProductRating.Key.class)
public class ProductRating {
    @Id
    @Column(name = "product_id")
    private Long productId;
    @Id
    @Column(name = "user_id")
    private Long userId;
    private short stars;
    @Column(name = "created_at")
    private Instant createdAt = com.doubleclick.marktinhome.common.Timestamps.now();

    public record Key(Long productId, Long userId) implements Serializable {
    }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public short getStars() { return stars; }
    public void setStars(short stars) { this.stars = stars; }
    public Instant getCreatedAt() { return createdAt; }
}
