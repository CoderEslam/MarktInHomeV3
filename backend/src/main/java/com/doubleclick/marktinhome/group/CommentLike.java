package com.doubleclick.marktinhome.group;

import jakarta.persistence.*;
import java.io.Serializable;

/** Read-side mapping of comment_likes; writes go through the idempotent insert in CommentLikeRepository. */
@Entity
@Table(name = "comment_likes")
@IdClass(CommentLike.Key.class)
public class CommentLike {
    @Id
    @Column(name = "comment_id")
    private Long commentId;
    @Id
    @Column(name = "user_id")
    private Long userId;

    protected CommentLike() {}

    public Long getCommentId() { return commentId; }
    public Long getUserId() { return userId; }

    public static class Key implements Serializable {
        private Long commentId;
        private Long userId;

        public Key() {}

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && java.util.Objects.equals(commentId, k.commentId)
                    && java.util.Objects.equals(userId, k.userId);
        }

        @Override
        public int hashCode() { return java.util.Objects.hash(commentId, userId); }
    }
}
