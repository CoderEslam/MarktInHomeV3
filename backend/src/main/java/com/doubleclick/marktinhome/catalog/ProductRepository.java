package com.doubleclick.marktinhome.catalog;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findByLegacyId(String legacyId);

    @Query("select p from Product p where p.discount > 0 order by p.discount desc, p.createdAt desc, p.id desc")
    List<Product> findTopDeals(Pageable limit);

    @Query("select p from Product p where p.childCategoryId in "
            + "(select c.id from ChildCategory c where c.parentId = ?1) order by p.createdAt desc, p.id desc")
    List<Product> findNewestInParent(Long parentId, Pageable limit);
}
