package com.doubleclick.marktinhome.catalog;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findByLegacyId(String legacyId);

    @Query("select p from Product p where p.deletedAt is null and p.discount > 0 order by p.discount desc, p.createdAt desc, p.id desc")
    List<Product> findTopDeals(Pageable limit);

    @Query("select p from Product p where p.childCategoryId in "
            + "(select c.id from ChildCategory c where c.parentId = ?1) and p.deletedAt is null order by p.createdAt desc, p.id desc")
    List<Product> findNewestInParent(Long parentId, Pageable limit);

    /** Counts every product row (soft-deleted included) in any of the given sub-categories. */
    @Query("select count(p) from Product p where p.childCategoryId in :ids")
    long countByChildCategoryIds(@Param("ids") java.util.Collection<Long> ids);

    /** Loads the product with a row lock (FOR UPDATE) so edits and deletes of one product run one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> lockById(@Param("id") long id);

    /**
     * Shared row lock on a live product (LOCK IN SHARE MODE); empty when it is gone or soft-deleted. Serialises
     * with delete: a locking read waits for the delete's row lock, then reads the latest committed row.
     */
    @Query(value = "select id from products where id = ?1 and deleted_at is null lock in share mode",
            nativeQuery = true)
    Optional<Long> lockLiveShared(Long id);

    Page<Product> findBySellerIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long sellerId, Pageable pageable);
}
