package com.doubleclick.marktinhome.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductCommentRepository extends JpaRepository<ProductComment, Long> {
    Page<ProductComment> findByProductIdOrderByCreatedAtDescIdDesc(Long productId, Pageable pageable);
}
