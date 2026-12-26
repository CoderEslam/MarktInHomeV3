package com.doubleclick.marktinhome.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ParentCategoryRepository extends JpaRepository<ParentCategory, Long> {
    List<ParentCategory> findAllByOrderBySortOrderAscNameAsc();

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from ParentCategory p where p.id = :id")
    java.util.Optional<ParentCategory> lockById(@org.springframework.data.repository.query.Param("id") long id);
}
