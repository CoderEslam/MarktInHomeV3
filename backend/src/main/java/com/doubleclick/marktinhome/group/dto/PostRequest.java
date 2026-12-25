package com.doubleclick.marktinhome.group.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PostRequest(@Size(max = 5000) String body, @Valid @Size(max = 10) List<PostMediaDto> media) {
}
