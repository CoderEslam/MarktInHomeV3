package com.doubleclick.marktinhome.group;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CommentLikeRepository extends JpaRepository<CommentLike, CommentLike.Key> {

    /** Idempotent: liking twice keeps one row. A no-op update rather than INSERT IGNORE, so FK errors still raise. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "INSERT INTO comment_likes (comment_id, user_id) VALUES (:commentId, :userId) "
            + "ON DUPLICATE KEY UPDATE user_id = user_id", nativeQuery = true)
    void add(@Param("commentId") long commentId, @Param("userId") long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "DELETE FROM comment_likes WHERE comment_id = :commentId AND user_id = :userId", nativeQuery = true)
    void remove(@Param("commentId") long commentId, @Param("userId") long userId);

    /** Rows of (comment id, like count); comments without likes are absent. */
    @Query(value = "select l.comment_id, count(*) from comment_likes l where l.comment_id in (:ids) group by l.comment_id",
            nativeQuery = true)
    List<Object[]> counts(@Param("ids") Collection<Long> ids);

    /** Ids of the given comments that the user liked. */
    @Query(value = "select l.comment_id from comment_likes l where l.user_id = :userId and l.comment_id in (:ids)",
            nativeQuery = true)
    List<Number> mine(@Param("userId") long userId, @Param("ids") Collection<Long> ids);
}
