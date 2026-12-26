package com.doubleclick.marktinhome.group.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PostCommentRequest(@NotBlank @Size(max = 2000) String body, Long parentCommentId) {
}
