package com.doubleclick.marktinhome.catalog;

import jakarta.persistence.*;

@Entity
@Table(name = "child_categories")
public class ChildCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "legacy_id")
    private String legacyId;
    @Column(name = "parent_id")
    private Long parentId;
    private String name;
    @Column(name = "image_url")
    private String imageUrl;

    public Long getId() { return id; }
    public String getLegacyId() { return legacyId; }
    public void setLegacyId(String legacyId) { this.legacyId = legacyId; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
}
