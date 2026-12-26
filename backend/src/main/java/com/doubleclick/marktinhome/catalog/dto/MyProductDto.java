package com.doubleclick.marktinhome.catalog.dto;

import java.math.BigDecimal;

public record MyProductDto(long id, String name, BigDecimal price, BigDecimal lastPrice, BigDecimal discount,
                           String imageUrl, String condition, String createdAt, String updatedAt) {
}
