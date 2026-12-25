package com.doubleclick.marktinhome.catalog;

import jakarta.persistence.*;

@Entity
@Table(name = "product_images")
public class ProductImage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "product_id")
    private Long productId;
    private String url;
    private int position;

    public ProductImage() { }
    public ProductImage(Long productId, String url, int position) {
        this.productId = productId; this.url = url; this.position = position;
    }
    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public String getUrl() { return url; }
    public int getPosition() { return position; }
}
