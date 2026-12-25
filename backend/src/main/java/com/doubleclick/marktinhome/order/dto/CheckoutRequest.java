package com.doubleclick.marktinhome.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CheckoutRequest(
        @NotBlank @Size(max = 100) String recipientName,
        @NotBlank @Size(max = 30) String phone,
        @Size(max = 30) String altPhone,
        @NotBlank @Size(max = 500) String address,
        Double latitude,
        Double longitude) {
}
