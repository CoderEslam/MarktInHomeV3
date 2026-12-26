package com.doubleclick.marktinhome.catalog.dto;

import jakarta.validation.constraints.*;

public record CategoryRequest(
        @NotBlank(message = "Enter a name.") @Size(max = 100, message = "Enter a name of up to 100 characters.") String name,
        @Size(max = 1024, message = "The image link is too long.") String imageUrl,
        @NotNull(message = "Choose a sort order from 0 to 9999.") @Min(value = 0, message = "Choose a sort order from 0 to 9999.")
        @Max(value = 9999, message = "Choose a sort order from 0 to 9999.") Integer sortOrder) {
}
