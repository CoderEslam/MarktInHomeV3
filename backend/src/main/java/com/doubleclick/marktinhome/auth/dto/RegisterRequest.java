package com.doubleclick.marktinhome.auth.dto;

import com.doubleclick.marktinhome.common.ByteSize;
import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank @Size(max = 100) String name,
        @Email @NotBlank @Size(max = 254) String email,
        @NotBlank @Size(min = 8) @ByteSize String password,
        @Size(max = 30) String phone) {

    public RegisterRequest {
        email = email == null ? null : email.trim();
    }
}
