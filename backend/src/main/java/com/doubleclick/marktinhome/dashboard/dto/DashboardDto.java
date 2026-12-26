package com.doubleclick.marktinhome.dashboard.dto;

import java.math.BigDecimal;
import java.util.List;

public record DashboardDto(int year, int month, List<Integer> years,
                           BigDecimal totalSales, int totalOrders,
                           BigDecimal yearSales, int yearOrders,
                           List<MonthStat> months, List<DayStat> days,
                           List<OrderLocation> locations) {
}
