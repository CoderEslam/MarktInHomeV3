package com.doubleclick.marktinhome.dashboard;

import com.doubleclick.marktinhome.order.Order;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

/** A seller's ACCEPTED orders for the dashboard; buckets are grouped in Java, in the caller's time zone. */
public interface DashboardRepository extends Repository<Order, Long> {

    /**
     * Rows of {createdAt (Instant), total (BigDecimal)} for every ACCEPTED order of the seller. JPQL, so Hibernate
     * reads created_at as UTC (hibernate.jdbc.time_zone) whatever the JVM's zone is.
     */
    @Query("select o.createdAt, o.total from ShopOrder o where o.sellerId = :sellerId "
            + "and o.status = com.doubleclick.marktinhome.order.OrderStatus.ACCEPTED")
    List<Object[]> acceptedSales(@Param("sellerId") long sellerId);

    /** Rows of {id, latitude, longitude, address, recipient_name}, newest first. */
    @Query(value = """
            SELECT o.id, o.latitude, o.longitude, o.address, o.recipient_name
            FROM orders o
            WHERE o.seller_id = :sellerId AND o.status = 'ACCEPTED'
              AND o.created_at >= :start AND o.created_at < :end
              AND o.latitude IS NOT NULL AND o.longitude IS NOT NULL
            ORDER BY o.created_at DESC, o.id DESC
            LIMIT 500
            """, nativeQuery = true)
    List<Object[]> locations(@Param("sellerId") long sellerId,
                             @Param("start") Instant start, @Param("end") Instant end);
}
