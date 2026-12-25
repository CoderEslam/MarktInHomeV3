package com.doubleclick.marktinhome.group;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface GroupRepository extends JpaRepository<Group, Long> {

    Optional<Group> findByLegacyId(String legacyId);

    /** Name search, case-insensitive; the caller escapes %, _ and backslash in the pattern. */
    @Query(value = "select * from groups g where g.name ilike :like escape '\\' order by g.created_at desc, g.id desc",
            countQuery = "select count(*) from groups g where g.name ilike :like escape '\\'",
            nativeQuery = true)
    Page<Group> search(@Param("like") String like, Pageable pageable);

    /** Rows of (group id, post count) for the given groups; groups without posts are absent. */
    @Query(value = "select p.group_id, count(*) from posts p where p.group_id in (:ids) group by p.group_id",
            nativeQuery = true)
    List<Object[]> postCounts(@Param("ids") Collection<Long> ids);

    @Query(value = "select count(*) from posts p where p.group_id = :id", nativeQuery = true)
    long postCount(@Param("id") long id);
}
