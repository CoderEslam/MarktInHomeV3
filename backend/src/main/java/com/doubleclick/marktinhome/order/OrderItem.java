package com.doubleclick.marktinhome.order;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "order_id")
    private Long orderId;
    @Column(name = "product_id")
    private Long productId;
    private int quantity;
    @Column(name = "unit_price")
    private BigDecimal unitPrice;
    private String color = "";
    private String size = "";

    protected OrderItem() {
    }

    public OrderItem(Long orderId, Long productId, int quantity, BigDecimal unitPrice, String color, String size) {
        this.orderId = orderId;
        this.productId = productId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.color = color;
        this.size = size;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public Long getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public String getColor() { return color; }
    public String getSize() { return size; }
}
