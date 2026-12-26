package com.doubleclick.marktinhome.catalog.dto;

import jakarta.validation.constraints.*;

public record AdRequest(
        @Size(max = 500, message = "Write up to 500 characters.") String text,
        @NotBlank(message = "Add an image.") @Size(max = 1024, message = "The image link is too long.") String imageUrl) {
}
