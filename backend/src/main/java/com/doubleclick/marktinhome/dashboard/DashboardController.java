package com.doubleclick.marktinhome.dashboard;

import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.dashboard.dto.DashboardDto;
import com.doubleclick.marktinhome.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<DashboardDto> dashboard(@AuthenticationPrincipal CurrentUser me,
                                               @RequestParam(required = false) Integer year,
                                               @RequestParam(required = false) Integer month,
                                               @RequestParam(required = false) String tz) {
        return ApiResponse.ok(service.dashboard(me.id(), year, month, tz));
    }
}
