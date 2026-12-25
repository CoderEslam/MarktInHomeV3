package com.doubleclick.marktinhome.group;

import jakarta.persistence.*;
import java.io.Serializable;

/** Read-side mapping of post_reactions; writes go through the atomic upsert in PostReactionRepository. */
@Entity
@Table(name = "post_reactions")
@IdClass(PostReaction.Key.class)
public class PostReaction {
    @Id
    @Column(name = "post_id")
    private Long postId;
    @Id
    @Column(name = "user_id")
    private Long userId;
    @Enumerated(EnumType.STRING)
    private ReactionType reaction;

    protected PostReaction() {}

    public Long getPostId() { return postId; }
    public Long getUserId() { return userId; }
    public ReactionType getReaction() { return reaction; }

    public static class Key implements Serializable {
        private Long postId;
        private Long userId;

        public Key() {}

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && java.util.Objects.equals(postId, k.postId)
                    && java.util.Objects.equals(userId, k.userId);
        }

        @Override
        public int hashCode() { return java.util.Objects.hash(postId, userId); }
    }
}
