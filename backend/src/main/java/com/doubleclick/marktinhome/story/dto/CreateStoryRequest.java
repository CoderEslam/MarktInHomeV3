package com.doubleclick.marktinhome.story.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateStoryRequest(@NotBlank @Size(max = 1024) String imageUrl) {
}
