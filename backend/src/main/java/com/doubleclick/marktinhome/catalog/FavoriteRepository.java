package com.doubleclick.marktinhome.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface FavoriteRepository extends JpaRepository<Favorite, Favorite.Key> {

    @Query("select f.productId from Favorite f where f.userId = ?1 order by f.createdAt desc, f.productId desc")
    List<Long> findProductIdsNewestFirst(Long userId);

    boolean existsByUserIdAndProductId(Long userId, Long productId);

    @Modifying
    @Query(value = "insert into favorites (user_id, product_id) values (?1, ?2) "
            + "on duplicate key update user_id = user_id",
            nativeQuery = true)
    void insertIfAbsent(Long userId, Long productId);

    @Modifying
    @Query("delete from Favorite f where f.userId = ?1 and f.productId = ?2")
    void remove(Long userId, Long productId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Favorite f where f.productId = ?1")
    void deleteByProductId(Long productId);
}
