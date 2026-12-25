package com.doubleclick.marktinhome.cart;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByUserIdOrderByCreatedAtAscIdAsc(Long userId);

    Optional<CartItem> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("delete from CartItem c where c.userId = ?1")
    void deleteAllForUser(Long userId);

    /** Atomic add-or-merge; quantities are summed and capped at 99. */
    @Modifying
    @Query(value = "insert into cart_items (user_id, product_id, quantity, color, size) values (?1, ?2, ?3, ?4, ?5) "
            + "on conflict (user_id, product_id, color, size) "
            + "do update set quantity = least(99, cart_items.quantity + excluded.quantity)",
            nativeQuery = true)
    void upsert(Long userId, Long productId, int quantity, String color, String size);
}
