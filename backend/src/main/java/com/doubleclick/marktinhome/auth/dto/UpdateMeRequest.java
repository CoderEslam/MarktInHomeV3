package com.doubleclick.marktinhome.auth.dto;

import jakarta.validation.constraints.*;

public record UpdateMeRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 30) String phone,
        @Size(max = 500) String address,
        @Size(max = 1000) String imageUrl) {
}
