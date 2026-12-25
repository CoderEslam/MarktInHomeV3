package com.doubleclick.marktinhome.cart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AddToCartRequest(@NotNull Long productId, @Min(1) @Max(99) int quantity, @Size(max = 64) String color,
                               @Size(max = 64) String size) {
}
