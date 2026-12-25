package com.doubleclick.marktinhome.notification;

import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.notification.dto.DeviceRequest;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me/devices")
public class DeviceController {

    private final DeviceTokenRepository devices;

    public DeviceController(DeviceTokenRepository devices) {
        this.devices = devices;
    }

    @PostMapping
    public ApiResponse<Object> register(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody DeviceRequest req) {
        devices.upsert(me.id(), req.token().trim(), req.platform());
        return ApiResponse.ok(null);
    }
}
