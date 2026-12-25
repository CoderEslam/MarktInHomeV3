package com.doubleclick.marktinhome.auth.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank @Size(max = 100) String name,
        @Email @NotBlank String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        String phone) {

    public RegisterRequest {
        email = email == null ? null : email.trim();
    }
}
