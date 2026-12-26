package com.doubleclick.marktinhome.group;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PostCommentRepository extends JpaRepository<PostComment, Long> {

    /** Loads the comment with a share lock (LOCK IN SHARE MODE): it can't be deleted before a reply to it commits. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select c from PostComment c where c.id = :id")
    Optional<PostComment> shareLockById(@Param("id") long id);

    Page<PostComment> findByPostIdAndParentCommentIdIsNullOrderByCreatedAtAscIdAsc(Long postId, Pageable pageable);

    Page<PostComment> findByParentCommentIdOrderByCreatedAtAscIdAsc(Long parentId, Pageable pageable);

    /** Rows of (comment id, reply count); comments without replies are absent. */
    @Query(value = "select c.parent_comment_id, count(*) from post_comments c where c.parent_comment_id in (:ids) "
            + "group by c.parent_comment_id", nativeQuery = true)
    List<Object[]> replyCounts(@Param("ids") Collection<Long> ids);

    /** Bulk delete so the database cascades to replies and likes. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from PostComment c where c.id = :id")
    void deleteByCommentId(@Param("id") long id);
}
