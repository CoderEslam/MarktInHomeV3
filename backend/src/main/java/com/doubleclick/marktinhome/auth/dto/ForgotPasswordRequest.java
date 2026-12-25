package com.doubleclick.marktinhome.auth.dto;

import jakarta.validation.constraints.*;

public record ForgotPasswordRequest(@Email @NotBlank @Size(max = 254) String email) {

    public ForgotPasswordRequest {
        email = email == null ? null : email.trim();
    }
}
