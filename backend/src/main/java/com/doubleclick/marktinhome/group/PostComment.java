package com.doubleclick.marktinhome.group;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "post_comments")
public class PostComment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "post_id")
    private Long postId;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "parent_comment_id")
    private Long parentCommentId;
    private String body;
    @Column(name = "created_at")
    private Instant createdAt;

    protected PostComment() {}

    public PostComment(Long postId, Long userId, Long parentCommentId, String body, Instant createdAt) {
        this.postId = postId;
        this.userId = userId;
        this.parentCommentId = parentCommentId;
        this.body = body;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getPostId() { return postId; }
    public Long getUserId() { return userId; }
    public Long getParentCommentId() { return parentCommentId; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
}
