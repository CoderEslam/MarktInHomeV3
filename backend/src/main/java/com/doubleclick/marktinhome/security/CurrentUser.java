package com.doubleclick.marktinhome.security;

import com.doubleclick.marktinhome.user.Role;

public record CurrentUser(long id, String email, Role role) {
}
