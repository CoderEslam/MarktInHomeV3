package com.doubleclick.marktinhome.catalog;

import jakarta.persistence.*;

@Entity
@Table(name = "product_sizes")
public class ProductSize {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "product_id")
    private Long productId;
    private String label;
    private int position;

    public ProductSize() { }
    public ProductSize(Long productId, String label, int position) {
        this.productId = productId; this.label = label; this.position = position;
    }
    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public String getLabel() { return label; }
    public int getPosition() { return position; }
}
