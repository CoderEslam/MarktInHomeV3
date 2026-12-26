package com.doubleclick.marktinhome.catalog.dto;

import jakarta.validation.constraints.*;

public record AdRequest(
        @Size(max = 500) String text,
        @NotBlank @Size(max = 1024) String imageUrl) {
}
