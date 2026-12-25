package com.doubleclick.marktinhome.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeviceRequest(@NotBlank @Size(max = 512) String token, @Size(max = 32) String platform) {
}
