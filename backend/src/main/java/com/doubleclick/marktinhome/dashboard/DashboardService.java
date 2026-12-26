package com.doubleclick.marktinhome.dashboard;

import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.dashboard.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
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
        // Region IDs only: offset forms ("+02:00", "UTC+2", "Z") have always been rejected, and still are.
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

        // One query for every ACCEPTED order; the year, month and day buckets are grouped here in the given zone.
        // (XAMPP's MariaDB has no time-zone tables, so CONVERT_TZ with a named zone would return NULL.)
        TreeSet<Integer> years = new TreeSet<>(Comparator.reverseOrder());
        years.add(now.getYear());
        BigDecimal totalSales = BigDecimal.ZERO;
        int totalOrders = 0;
        int[] mo = new int[13];
        BigDecimal[] ms = zeros(13);
        YearMonth ym = YearMonth.of(y, m);
        int len = ym.lengthOfMonth();
        int[] dc = new int[len + 1];
        BigDecimal[] ds = zeros(len + 1);
        for (Object[] r : repo.acceptedSales(sellerId)) {
            LocalDate day = ((Instant) r[0]).atZone(zone).toLocalDate();
            BigDecimal total = money(r[1]);
            years.add(day.getYear());
            totalOrders++;
            totalSales = totalSales.add(total);
            if (day.getYear() == y) {
                mo[day.getMonthValue()]++;
                ms[day.getMonthValue()] = ms[day.getMonthValue()].add(total);
                if (day.getMonthValue() == m) {
                    dc[day.getDayOfMonth()]++;
                    ds[day.getDayOfMonth()] = ds[day.getDayOfMonth()].add(total);
                }
            }
        }

        List<MonthStat> months = new ArrayList<>(12);
        int yearOrders = 0;
        BigDecimal yearSales = BigDecimal.ZERO;
        for (int i = 1; i <= 12; i++) {
            months.add(new MonthStat(i, mo[i], ms[i]));
            yearOrders += mo[i];
            yearSales = yearSales.add(ms[i]);
        }

        List<DayStat> days = new ArrayList<>(len);
        for (int d = 1; d <= len; d++) {
            days.add(new DayStat(d, dc[d], ds[d]));
        }

        Instant yStart = YearMonth.of(y, 1).atDay(1).atStartOfDay(zone).toInstant();
        Instant yEnd = YearMonth.of(y, 12).plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();
        List<OrderLocation> locations = repo.locations(sellerId, yStart, yEnd).stream()
                .map(r -> new OrderLocation(((Number) r[0]).longValue(), ((Number) r[1]).doubleValue(),
                        ((Number) r[2]).doubleValue(), (String) r[3], (String) r[4]))
                .toList();

        return new DashboardDto(y, m, List.copyOf(years), totalSales.setScale(2, RoundingMode.HALF_UP), totalOrders,
                yearSales.setScale(2, RoundingMode.HALF_UP), yearOrders, months, days, locations);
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
