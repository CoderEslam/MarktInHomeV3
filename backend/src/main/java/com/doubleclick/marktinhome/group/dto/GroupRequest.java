package com.doubleclick.marktinhome.group.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GroupRequest(
        @NotBlank(message = "Enter a name of up to 100 characters.")
        @Size(max = 100, message = "Enter a name of up to 100 characters.") String name,
        @NotBlank(message = "Enter details of up to 2000 characters.")
        @Size(max = 2000, message = "Enter details of up to 2000 characters.") String details,
        @Size(max = 1024, message = "The link is too long.") String imageUrl,
        @Size(max = 1024, message = "The link is too long.") String coverUrl) {
}
