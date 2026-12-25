package com.doubleclick.marktinhome.auth.dto;

import jakarta.validation.constraints.*;

public record LoginRequest(@Email @NotBlank String email, @NotBlank String password, String deviceName) {

    public LoginRequest {
        email = email == null ? null : email.trim();
    }
}
