package com.doubleclick.marktinhome.group.dto;

/** type is IMAGE or VIDEO; it is a String so an unknown value is a 422 on media, not on the body. */
public record PostMediaDto(String url, String type) {
}
