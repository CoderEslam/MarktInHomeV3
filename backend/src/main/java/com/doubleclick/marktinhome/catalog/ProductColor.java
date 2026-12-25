package com.doubleclick.marktinhome.catalog;

import jakarta.persistence.*;

@Entity
@Table(name = "product_colors")
public class ProductColor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "product_id")
    private Long productId;
    private String name;
    private String hex;
    private int position;

    public ProductColor() { }
    public ProductColor(Long productId, String name, String hex, int position) {
        this.productId = productId; this.name = name; this.hex = hex; this.position = position;
    }
    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public String getName() { return name; }
    public String getHex() { return hex; }
    public int getPosition() { return position; }
}
