package com.doubleclick.marktinhome.story.dto;

import com.doubleclick.marktinhome.catalog.dto.UserRef;

import java.util.List;

/** stories are oldest first. */
public record StoryUserDto(UserRef user, boolean mine, List<StoryDto> stories) {
}
