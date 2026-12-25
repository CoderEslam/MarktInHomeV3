package com.doubleclick.marktinhome.auth.dto;

import jakarta.validation.constraints.*;

public record ResetPasswordRequest(
        @Email @NotBlank String email,
        @NotNull @Pattern(regexp = "\\d{6}") String code,
        @NotBlank @Size(min = 8, max = 72) String password) {

    public ResetPasswordRequest {
        email = email == null ? null : email.trim();
    }
}
