package com.doubleclick.marktinhome.order.dto;

import java.math.BigDecimal;

public record OrderItemDto(long productId, String name, String imageUrl, int quantity, BigDecimal unitPrice,
                           String color, String size, BigDecimal lineTotal) {
}
