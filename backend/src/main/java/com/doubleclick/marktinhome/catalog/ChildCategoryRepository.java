package com.doubleclick.marktinhome.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChildCategoryRepository extends JpaRepository<ChildCategory, Long> {
    List<ChildCategory> findAllByOrderByNameAsc();
}
