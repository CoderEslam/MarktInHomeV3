package com.doubleclick.marktinhome.catalog;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;

@Entity
@Table(name = "favorites")
@IdClass(Favorite.Key.class)
public class Favorite {
    @Id
    @Column(name = "user_id")
    private Long userId;
    @Id
    @Column(name = "product_id")
    private Long productId;
    @Column(name = "created_at")
    private Instant createdAt = com.doubleclick.marktinhome.common.Timestamps.now();

    public record Key(Long userId, Long productId) implements Serializable {
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Instant getCreatedAt() { return createdAt; }
}
