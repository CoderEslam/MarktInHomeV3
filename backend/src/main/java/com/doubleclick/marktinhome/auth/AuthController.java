package com.doubleclick.marktinhome.auth;

import com.doubleclick.marktinhome.auth.dto.*;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.notification.DeviceTokenRepository;
import com.doubleclick.marktinhome.security.CurrentUser;
import com.doubleclick.marktinhome.security.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;
    private final TokenService tokens;
    private final DeviceTokenRepository devices;

    public AuthController(AuthService auth, TokenService tokens, DeviceTokenRepository devices) {
        this.auth = auth;
        this.tokens = tokens;
        this.devices = devices;
    }

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ApiResponse.ok(auth.register(req));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return ApiResponse.ok(auth.login(req));
    }

    @PostMapping("/logout")
    public ApiResponse<Object> logout(HttpServletRequest request, @AuthenticationPrincipal CurrentUser me,
                                      @RequestBody(required = false) LogoutRequest body) {
        if (body != null && body.deviceToken() != null && !body.deviceToken().isBlank() && me != null) {
            devices.deleteByTokenAndUserId(body.deviceToken().trim(), me.id());
        }
        String header = request.getHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            tokens.revoke(header.substring(7).trim());
        }
        return ApiResponse.ok(null);
    }

    @PostMapping("/forgot-password")
    public ApiResponse<Object> forgot(@Valid @RequestBody ForgotPasswordRequest req) {
        auth.forgotPassword(req.email());
        return ApiResponse.ok(null);
    }

    @PostMapping("/reset-password")
    public ApiResponse<Object> reset(@Valid @RequestBody ResetPasswordRequest req) {
        auth.resetPassword(req);
        return ApiResponse.ok(null);
    }
}
