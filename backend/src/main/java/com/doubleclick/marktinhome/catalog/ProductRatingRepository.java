package com.doubleclick.marktinhome.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ProductRatingRepository extends JpaRepository<ProductRating, ProductRating.Key> {

    @Query("select r.stars from ProductRating r where r.productId = ?1 and r.userId = ?2")
    Optional<Short> findStars(Long productId, Long userId);

    @Modifying
    @Query(value = "insert into product_ratings (product_id, user_id, stars) values (?1, ?2, ?3) "
            + "on conflict (product_id, user_id) do update set stars = excluded.stars", nativeQuery = true)
    void upsert(Long productId, Long userId, int stars);

    /** Locks the product row so concurrent ratings of one product recompute one after another. */
    @Query(value = "select id from products where id = ?1 for update", nativeQuery = true)
    Long lockProduct(Long productId);

    @Modifying
    @Query(value = "update products set "
            + "avg_rating = coalesce((select round(avg(stars), 2) from product_ratings where product_id = ?1), 0), "
            + "rating_count = (select count(*) from product_ratings where product_id = ?1) "
            + "where id = ?1", nativeQuery = true)
    void recomputeAggregates(Long productId);

    @Query(value = "select avg_rating, rating_count from products where id = ?1", nativeQuery = true)
    java.util.List<Object[]> aggregates(Long productId);
}
