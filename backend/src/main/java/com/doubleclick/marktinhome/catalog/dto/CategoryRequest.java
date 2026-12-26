package com.doubleclick.marktinhome.catalog.dto;

import jakarta.validation.constraints.*;

public record CategoryRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 1024) String imageUrl,
        @NotNull @Min(0) @Max(9999) Integer sortOrder) {
}
