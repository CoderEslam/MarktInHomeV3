package com.doubleclick.marktinhome.catalog.dto;

public record CommentDto(long id, String body, String createdAt, UserRef user) {
}
