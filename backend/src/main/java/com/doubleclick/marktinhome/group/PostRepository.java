package com.doubleclick.marktinhome.group;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {

    Page<Post> findByGroupIdOrderByCreatedAtDescIdDesc(Long groupId, Pageable pageable);

    /** Bulk delete so the database cascades to media, reactions, comments and likes. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Post p where p.id = :id")
    void deleteByPostId(@Param("id") long id);

    /** Rows of (post id, comments plus replies); posts without comments are absent. */
    @Query(value = "select c.post_id, count(*) from post_comments c where c.post_id in (:ids) group by c.post_id",
            nativeQuery = true)
    List<Object[]> commentCounts(@Param("ids") Collection<Long> ids);
}
