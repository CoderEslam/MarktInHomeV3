package com.doubleclick.marktinhome.cart.dto;

import com.doubleclick.marktinhome.catalog.dto.ProductSummaryDto;

import java.math.BigDecimal;

public record CartItemDto(long id, ProductSummaryDto product, int quantity, String color, String size, BigDecimal lineTotal) {
}
