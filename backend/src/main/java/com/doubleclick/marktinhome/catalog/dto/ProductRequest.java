package com.doubleclick.marktinhome.catalog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record ProductRequest(
        @NotBlank(message = "Enter a product name.") @Size(max = 255, message = "The name is at most 255 characters.")
        String name,
        @Size(max = 20000, message = "The description is at most 20000 characters.")
        String descriptionHtml,
        @NotNull(message = "Enter a price.") @DecimalMin(value = "0", message = "The price can't be negative.")
        @Digits(integer = 10, fraction = 2, message = "The price has at most 10 digits and 2 decimals.")
        BigDecimal price,
        @DecimalMin(value = "0", message = "The old price can't be negative.")
        @Digits(integer = 10, fraction = 2, message = "The old price has at most 10 digits and 2 decimals.")
        BigDecimal lastPrice,
        @NotNull(message = "Choose NEW or USED.") String condition,
        @NotNull(message = "Choose a sub-category.") Long childCategoryId,
        Long trademarkId,
        @NotNull(message = "Add 1 to 10 photos.") @Size(min = 1, max = 10, message = "Add 1 to 10 photos.")
        List<String> images,
        @Valid @Size(max = 20, message = "Add at most 20 colors.") List<ColorRequest> colors,
        @Size(max = 20, message = "Add at most 20 sizes.")
        List<@NotBlank(message = "A size can't be empty.") @Size(max = 64, message = "A size is at most 64 characters.") String> sizes,
        @Size(max = 500, message = "The keywords are at most 500 characters.") String keywords) {
}
