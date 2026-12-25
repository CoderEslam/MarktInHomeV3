package com.doubleclick.marktinhome.catalog.dto;

import java.math.BigDecimal;

public record ProductSummaryDto(long id, String name, BigDecimal price, BigDecimal lastPrice, BigDecimal discount,
                                String imageUrl, BigDecimal avgRating, int ratingCount, String condition) {
}
