package com.doubleclick.marktinhome.auth.dto;

import com.doubleclick.marktinhome.common.ByteSize;
import jakarta.validation.constraints.*;

public record ResetPasswordRequest(
        @Email @NotBlank @Size(max = 254) String email,
        @NotNull @Pattern(regexp = "\\d{6}") String code,
        @NotBlank @Size(min = 8) @ByteSize String password) {

    public ResetPasswordRequest {
        email = email == null ? null : email.trim();
    }
}
