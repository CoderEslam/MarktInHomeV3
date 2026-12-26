package com.doubleclick.marktinhome.dashboard;

import com.doubleclick.marktinhome.order.Order;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

/** Native aggregates over a seller's ACCEPTED orders; ranges are on created_at so the seller/status/created index is used. */
public interface DashboardRepository extends Repository<Order, Long> {

    /** Rows of {year, orders, sales}, one per calendar year (in the given zone). */
    @Query(value = """
            SELECT date_part('year', o.created_at AT TIME ZONE CAST(:tz AS text)) AS y, count(*), coalesce(sum(o.total), 0)
            FROM orders o
            WHERE o.seller_id = :sellerId AND o.status = 'ACCEPTED'
            GROUP BY 1
            """, nativeQuery = true)
    List<Object[]> yearTotals(@Param("sellerId") long sellerId, @Param("tz") String tz);

    /** Rows of {month, orders, sales} for [start, end). */
    @Query(value = """
            SELECT date_part('month', o.created_at AT TIME ZONE CAST(:tz AS text)) AS m, count(*), coalesce(sum(o.total), 0)
            FROM orders o
            WHERE o.seller_id = :sellerId AND o.status = 'ACCEPTED'
              AND o.created_at >= :start AND o.created_at < :end
            GROUP BY 1
            """, nativeQuery = true)
    List<Object[]> monthTotals(@Param("sellerId") long sellerId, @Param("tz") String tz,
                               @Param("start") Instant start, @Param("end") Instant end);

    /** Rows of {day, orders, sales} for [start, end). */
    @Query(value = """
            SELECT date_part('day', o.created_at AT TIME ZONE CAST(:tz AS text)) AS d, count(*), coalesce(sum(o.total), 0)
            FROM orders o
            WHERE o.seller_id = :sellerId AND o.status = 'ACCEPTED'
              AND o.created_at >= :start AND o.created_at < :end
            GROUP BY 1
            """, nativeQuery = true)
    List<Object[]> dayTotals(@Param("sellerId") long sellerId, @Param("tz") String tz,
                             @Param("start") Instant start, @Param("end") Instant end);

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
