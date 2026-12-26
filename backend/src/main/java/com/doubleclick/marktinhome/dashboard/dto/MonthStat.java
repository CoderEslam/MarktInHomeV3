package com.doubleclick.marktinhome.dashboard.dto;

import java.math.BigDecimal;

public record MonthStat(int month, int orders, BigDecimal sales) {
}
