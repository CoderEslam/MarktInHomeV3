package com.doubleclick.marktinhome.group;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "posts")
public class Post {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "legacy_id")
    private String legacyId;
    @Column(name = "group_id")
    private Long groupId;
    @Column(name = "author_id")
    private Long authorId;
    private String body;
    @Column(name = "created_at")
    private Instant createdAt;
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Post() {}

    public Post(Long groupId, Long authorId, String body, Instant createdAt) {
        this.groupId = groupId;
        this.authorId = authorId;
        this.body = body;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public Long getId() { return id; }
    public String getLegacyId() { return legacyId; }
    public Long getGroupId() { return groupId; }
    public Long getAuthorId() { return authorId; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setBody(String body) { this.body = body; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
