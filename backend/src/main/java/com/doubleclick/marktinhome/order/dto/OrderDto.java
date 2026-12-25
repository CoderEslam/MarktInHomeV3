package com.doubleclick.marktinhome.order.dto;

import com.doubleclick.marktinhome.catalog.dto.UserRef;

import java.math.BigDecimal;
import java.util.List;

public record OrderDto(long id, String status, UserRef buyer, UserRef seller, String recipientName, String phone,
                       String altPhone, String address, Double latitude, Double longitude, BigDecimal total,
                       String createdAt, String decidedAt, List<OrderItemDto> items) {
}
