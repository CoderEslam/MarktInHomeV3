package com.doubleclick.marktinhome.auth;

import com.doubleclick.marktinhome.auth.dto.*;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.notification.DeviceTokenRepository;
import com.doubleclick.marktinhome.security.CurrentUser;
import com.doubleclick.marktinhome.security.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;
    private final TokenService tokens;
    private final DeviceTokenRepository devices;
    private final ObjectMapper json;

    public AuthController(AuthService auth, TokenService tokens, DeviceTokenRepository devices, ObjectMapper json) {
        this.auth = auth;
        this.tokens = tokens;
        this.devices = devices;
        this.json = json;
    }

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ApiResponse.ok(auth.register(req));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return ApiResponse.ok(auth.login(req));
    }

    /**
     * Revokes the token whatever comes with it: the body (JSON with an optional deviceToken) is read here,
     * leniently, so a form, plain text, broken JSON or no body never stops the logout.
     */
    @PostMapping("/logout")
    public ApiResponse<Object> logout(HttpServletRequest request, @AuthenticationPrincipal CurrentUser me) {
        String deviceToken = deviceToken(request);
        if (deviceToken != null && !deviceToken.isBlank() && me != null) {
            devices.deleteByTokenAndUserId(deviceToken.trim(), me.id());
        }
        String header = request.getHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            tokens.revoke(header.substring(7).trim());
        }
        return ApiResponse.ok(null);
    }

    /** The deviceToken of a JSON body; null for anything else (no body, another format, unreadable). */
    private String deviceToken(HttpServletRequest request) {
        try {
            byte[] raw = request.getInputStream().readAllBytes();
            if (raw.length == 0) return null;
            LogoutRequest body = json.readValue(raw, LogoutRequest.class);
            return body == null ? null : body.deviceToken();
        } catch (IOException | JacksonException e) {
            return null;
        }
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
