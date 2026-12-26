package com.doubleclick.marktinhome.group.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PostRequest(@Size(max = 5000, message = "A post can be up to 5000 characters.") String body,
                          @Valid List<PostMediaDto> media) {
}
