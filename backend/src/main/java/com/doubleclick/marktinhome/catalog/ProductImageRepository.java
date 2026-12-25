package com.doubleclick.marktinhome.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {
    List<ProductImage> findByProductIdInOrderByProductIdAscPositionAscIdAsc(Collection<Long> productIds);
}
