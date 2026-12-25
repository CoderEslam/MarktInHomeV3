package com.doubleclick.marktinhome.order;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Page<Order> findByBuyerIdOrderByCreatedAtDescIdDesc(Long buyerId, Pageable pageable);

    Page<Order> findBySellerIdOrderByCreatedAtDescIdDesc(Long sellerId, Pageable pageable);

    Page<Order> findBySellerIdAndStatusOrderByCreatedAtDescIdDesc(Long sellerId, OrderStatus status, Pageable pageable);

    /** Row lock so two concurrent decisions are serialised. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = ?1")
    Optional<Order> lockById(Long id);
}
