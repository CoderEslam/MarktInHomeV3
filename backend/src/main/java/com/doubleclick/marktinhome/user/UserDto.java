package com.doubleclick.marktinhome.user;

public record UserDto(long id, String name, String email, String phone, String address, String imageUrl, String role) {
    public static UserDto of(User u) {
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getPhone(), u.getAddress(), u.getImageUrl(), u.getRole().name());
    }
}
