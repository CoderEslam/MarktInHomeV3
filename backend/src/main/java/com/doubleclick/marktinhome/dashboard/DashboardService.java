package com.doubleclick.marktinhome.dashboard;

import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.dashboard.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;

@Service
public class DashboardService {

    private final DashboardRepository repo;

    public DashboardService(DashboardRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public DashboardDto dashboard(long sellerId, Integer year, Integer month, String tz) {
        String name = tz == null || tz.isBlank() ? "UTC" : tz.trim();
        // Region IDs only: offset forms ("+02:00", "UTC+2") mean the opposite sign to Postgres AT TIME ZONE.
        if (!ZoneId.getAvailableZoneIds().contains(name)) {
            throw ApiException.unprocessable("tz", "Unknown time zone.");
        }
        ZoneId zone = ZoneId.of(name);
        YearMonth now = YearMonth.now(zone);
        int y = year == null ? now.getYear() : year;
        int m = month == null ? now.getMonthValue() : month;
        if (m < 1 || m > 12) {
            throw ApiException.unprocessable("month", "Choose a month from 1 to 12.");
        }
        if (y < 2000 || y > 2100) {
            throw ApiException.unprocessable("year", "Choose a year from 2000 to 2100.");
        }
        String zoneId = zone.getId();

        TreeSet<Integer> years = new TreeSet<>(Comparator.reverseOrder());
        years.add(now.getYear());
        BigDecimal totalSales = BigDecimal.ZERO;
        int totalOrders = 0;
        for (Object[] r : repo.yearTotals(sellerId, zoneId)) {
            years.add(((Number) r[0]).intValue());
            totalOrders += ((Number) r[1]).intValue();
            totalSales = totalSales.add(money(r[2]));
        }

        Instant yStart = YearMonth.of(y, 1).atDay(1).atStartOfDay(zone).toInstant();
        Instant yEnd = YearMonth.of(y, 12).plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();
        int[] mo = new int[13];
        BigDecimal[] ms = zeros(13);
        fill(repo.monthTotals(sellerId, zoneId, yStart, yEnd), mo, ms);
        List<MonthStat> months = new ArrayList<>(12);
        int yearOrders = 0;
        BigDecimal yearSales = BigDecimal.ZERO;
        for (int i = 1; i <= 12; i++) {
            months.add(new MonthStat(i, mo[i], ms[i]));
            yearOrders += mo[i];
            yearSales = yearSales.add(ms[i]);
        }

        YearMonth ym = YearMonth.of(y, m);
        int len = ym.lengthOfMonth();
        Instant mStart = ym.atDay(1).atStartOfDay(zone).toInstant();
        Instant mEnd = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();
        int[] dc = new int[len + 2];
        BigDecimal[] ds = zeros(len + 2);
        fill(repo.dayTotals(sellerId, zoneId, mStart, mEnd), dc, ds);
        List<DayStat> days = new ArrayList<>(len);
        for (int d = 1; d <= len; d++) {
            days.add(new DayStat(d, dc[d], ds[d]));
        }

        List<OrderLocation> locations = repo.locations(sellerId, yStart, yEnd).stream()
                .map(r -> new OrderLocation(((Number) r[0]).longValue(), ((Number) r[1]).doubleValue(),
                        ((Number) r[2]).doubleValue(), (String) r[3], (String) r[4]))
                .toList();

        return new DashboardDto(y, m, List.copyOf(years), totalSales.setScale(2, RoundingMode.HALF_UP), totalOrders,
                yearSales.setScale(2, RoundingMode.HALF_UP), yearOrders, months, days, locations);
    }

    private static void fill(List<Object[]> rows, int[] counts, BigDecimal[] sales) {
        for (Object[] r : rows) {
            int i = ((Number) r[0]).intValue();
            if (i >= 0 && i < counts.length) {
                counts[i] = ((Number) r[1]).intValue();
                sales[i] = money(r[2]);
            }
        }
    }

    private static BigDecimal[] zeros(int n) {
        BigDecimal[] a = new BigDecimal[n];
        Arrays.fill(a, BigDecimal.ZERO.setScale(2));
        return a;
    }

    private static BigDecimal money(Object o) {
        return new BigDecimal(o.toString()).setScale(2, RoundingMode.HALF_UP);
    }
}
