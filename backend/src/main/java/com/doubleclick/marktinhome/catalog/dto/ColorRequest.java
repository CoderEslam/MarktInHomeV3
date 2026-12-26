package com.doubleclick.marktinhome.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ColorRequest(
        @NotBlank(message = "Enter a color name.") @Size(max = 64, message = "A color name is at most 64 characters.")
        String name,
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "A color code looks like #RRGGBB.")
        String hex) {
}
