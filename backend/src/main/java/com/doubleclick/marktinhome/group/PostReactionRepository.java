package com.doubleclick.marktinhome.group;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PostReactionRepository extends JpaRepository<PostReaction, PostReaction.Key> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "INSERT INTO post_reactions (post_id, user_id, reaction) VALUES (:postId, :userId, :reaction) "
            + "ON CONFLICT (post_id, user_id) DO UPDATE SET reaction = EXCLUDED.reaction", nativeQuery = true)
    void upsert(@Param("postId") long postId, @Param("userId") long userId, @Param("reaction") String reaction);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "DELETE FROM post_reactions WHERE post_id = :postId AND user_id = :userId", nativeQuery = true)
    void remove(@Param("postId") long postId, @Param("userId") long userId);

    /** Rows of (post id, reaction count) for the given posts; posts without reactions are absent. */
    @Query(value = "select r.post_id, count(*) from post_reactions r where r.post_id in (:ids) group by r.post_id",
            nativeQuery = true)
    List<Object[]> counts(@Param("ids") Collection<Long> ids);

    /** Rows of (post id, reaction) holding the user's reaction on the given posts. */
    @Query(value = "select r.post_id, r.reaction from post_reactions r where r.user_id = :userId and r.post_id in (:ids)",
            nativeQuery = true)
    List<Object[]> mine(@Param("userId") long userId, @Param("ids") Collection<Long> ids);
}
