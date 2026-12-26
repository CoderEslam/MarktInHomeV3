package com.doubleclick.marktinhome.catalog.dto;

import jakarta.validation.constraints.*;

public record ChildCategoryRequest(
        @NotNull Long parentId,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 1024) String imageUrl) {
}
