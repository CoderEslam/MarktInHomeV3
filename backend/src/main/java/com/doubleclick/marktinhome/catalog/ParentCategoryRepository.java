package com.doubleclick.marktinhome.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ParentCategoryRepository extends JpaRepository<ParentCategory, Long> {
    List<ParentCategory> findAllByOrderBySortOrderAscNameAsc();
}
