package com.doubleclick.marktinhome.cart;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByUserIdOrderByCreatedAtAscIdAsc(Long userId);

    /** Row-locks the user's cart lines (checkout). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CartItem c where c.userId = ?1 order by c.createdAt, c.id")
    List<CartItem> lockForUser(Long userId);

    Optional<CartItem> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("delete from CartItem c where c.id in ?1")
    void deleteByIdIn(java.util.Collection<Long> ids);

    /** Atomic add-or-merge; quantities are summed and capped at 99. */
    @Modifying
    @Query(value = "insert into cart_items (user_id, product_id, quantity, color, size) values (?1, ?2, ?3, ?4, ?5) "
            + "on conflict (user_id, product_id, color, size) "
            + "do update set quantity = least(99, cart_items.quantity + excluded.quantity)",
            nativeQuery = true)
    void upsert(Long userId, Long productId, int quantity, String color, String size);

    /** Removes every cart line of a product (it was deleted by its seller). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from CartItem c where c.productId = ?1")
    void deleteByProductId(Long productId);
}
