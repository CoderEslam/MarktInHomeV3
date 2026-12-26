package com.doubleclick.marktinhome.order;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/** Maps table "orders"; the entity is named ShopOrder to stay clear of the JPQL "order" keyword. */
@Entity(name = "ShopOrder")
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "legacy_id")
    private String legacyId;
    @Column(name = "buyer_id")
    private Long buyerId;
    @Column(name = "seller_id")
    private Long sellerId;
    @Enumerated(EnumType.STRING)
    private OrderStatus status = OrderStatus.PENDING;
    @Column(name = "recipient_name")
    private String recipientName;
    private String phone;
    @Column(name = "alt_phone")
    private String altPhone;
    private String address;
    private Double latitude;
    private Double longitude;
    private BigDecimal total;
    @Column(name = "created_at")
    private Instant createdAt = com.doubleclick.marktinhome.common.Timestamps.now();
    @Column(name = "decided_at")
    private Instant decidedAt;

    public Long getId() { return id; }
    public String getLegacyId() { return legacyId; }
    public Long getBuyerId() { return buyerId; }
    public void setBuyerId(Long buyerId) { this.buyerId = buyerId; }
    public Long getSellerId() { return sellerId; }
    public void setSellerId(Long sellerId) { this.sellerId = sellerId; }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAltPhone() { return altPhone; }
    public void setAltPhone(String altPhone) { this.altPhone = altPhone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Instant decidedAt) { this.decidedAt = decidedAt; }
}
