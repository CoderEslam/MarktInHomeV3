package com.doubleclick.marktinhome.user;

import com.doubleclick.marktinhome.auth.dto.UpdateMeRequest;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me")
public class UserController {

    private final UserRepository users;

    public UserController(UserRepository users) {
        this.users = users;
    }

    @GetMapping
    public ApiResponse<UserDto> me(@AuthenticationPrincipal CurrentUser me) {
        return ApiResponse.ok(UserDto.of(load(me)));
    }

    @PutMapping
    @Transactional
    public ApiResponse<UserDto> update(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody UpdateMeRequest req) {
        User u = load(me);
        u.setName(req.name().trim());
        u.setPhone(req.phone());
        u.setAddress(req.address());
        u.setImageUrl(req.imageUrl());
        return ApiResponse.ok(UserDto.of(users.save(u)));
    }

    private User load(CurrentUser me) {
        return users.findById(me.id()).orElseThrow(() -> ApiException.notFound("User not found."));
    }
}
