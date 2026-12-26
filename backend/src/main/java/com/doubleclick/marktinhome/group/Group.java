package com.doubleclick.marktinhome.group;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "community_groups")
public class Group {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "legacy_id")
    private String legacyId;
    @Column(name = "owner_id")
    private Long ownerId;
    private String name;
    private String details;
    @Column(name = "image_url")
    private String imageUrl;
    @Column(name = "cover_url")
    private String coverUrl;
    @Column(name = "created_at")
    private Instant createdAt;

    protected Group() {}

    public Group(Long ownerId, String name, String details, String imageUrl, String coverUrl, Instant createdAt) {
        this.ownerId = ownerId;
        this.name = name;
        this.details = details;
        this.imageUrl = imageUrl;
        this.coverUrl = coverUrl;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getLegacyId() { return legacyId; }
    public Long getOwnerId() { return ownerId; }
    public String getName() { return name; }
    public String getDetails() { return details; }
    public String getImageUrl() { return imageUrl; }
    public String getCoverUrl() { return coverUrl; }
    public Instant getCreatedAt() { return createdAt; }

    public void setName(String name) { this.name = name; }
    public void setDetails(String details) { this.details = details; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
}
