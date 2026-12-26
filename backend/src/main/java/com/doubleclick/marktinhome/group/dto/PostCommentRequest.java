package com.doubleclick.marktinhome.group.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PostCommentRequest(
        @NotBlank(message = "Write a comment of up to 2000 characters.")
        @Size(max = 2000, message = "Write a comment of up to 2000 characters.") String body,
        Long parentCommentId) {
}
