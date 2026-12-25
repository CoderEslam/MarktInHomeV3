package com.doubleclick.marktinhome.group.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GroupRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 2000) String details,
        @Size(max = 1024) String imageUrl,
        @Size(max = 1024) String coverUrl) {
}
