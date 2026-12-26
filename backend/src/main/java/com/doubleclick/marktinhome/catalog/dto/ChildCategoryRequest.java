package com.doubleclick.marktinhome.catalog.dto;

import jakarta.validation.constraints.*;

public record ChildCategoryRequest(
        @NotNull(message = "Choose a parent category.") Long parentId,
        @NotBlank(message = "Enter a name.") @Size(max = 100, message = "Enter a name of up to 100 characters.") String name,
        @Size(max = 1024, message = "The image link is too long.") String imageUrl) {
}
