package com.doubleclick.marktinhome.catalog.dto;

import jakarta.validation.constraints.*;

public record TrademarkRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 1024) String imageUrl) {
}
