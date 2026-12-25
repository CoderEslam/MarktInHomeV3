package com.doubleclick.marktinhome.auth.dto;

import jakarta.validation.constraints.*;

public record LoginRequest(@Email @NotBlank @Size(max = 254) String email, @NotBlank String password,
                           @Size(max = 255) String deviceName) {

    public LoginRequest {
        email = email == null ? null : email.trim();
    }
}
