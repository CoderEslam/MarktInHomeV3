package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.HomeDto;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/home")
public class HomeController {

    private final HomeService home;

    public HomeController(HomeService home) {
        this.home = home;
    }

    @GetMapping
    public ApiResponse<HomeDto> home(@AuthenticationPrincipal CurrentUser me) {
        return ApiResponse.ok(home.home(me == null ? null : me.id()));
    }
}
