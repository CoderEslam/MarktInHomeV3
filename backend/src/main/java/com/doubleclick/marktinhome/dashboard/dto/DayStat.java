package com.doubleclick.marktinhome.dashboard.dto;

import java.math.BigDecimal;

public record DayStat(int day, int orders, BigDecimal sales) {
}
