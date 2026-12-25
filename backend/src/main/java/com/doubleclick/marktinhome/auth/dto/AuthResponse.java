package com.doubleclick.marktinhome.auth.dto;

import com.doubleclick.marktinhome.user.UserDto;

public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserDto user) {
}
