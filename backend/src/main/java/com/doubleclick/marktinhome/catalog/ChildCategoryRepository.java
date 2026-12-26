package com.doubleclick.marktinhome.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChildCategoryRepository extends JpaRepository<ChildCategory, Long> {
    List<ChildCategory> findAllByOrderByNameAsc();

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from ChildCategory c where c.id = :id")
    java.util.Optional<ChildCategory> lockById(@org.springframework.data.repository.query.Param("id") long id);

    /** Locks every child of the parent (FOR UPDATE), in id order. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from ChildCategory c where c.parentId = :parentId order by c.id")
    List<ChildCategory> lockByParentId(@org.springframework.data.repository.query.Param("parentId") long parentId);
}
