package com.doubleclick.marktinhome.common;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/test")
class TestEnvelopeController {

    record Body(@NotBlank String name) {
    }

    @GetMapping("/ok")
    ApiResponse<Map<String, Integer>> ok() {
        return ApiResponse.ok(Map.of("a", 1));
    }

    @GetMapping("/missing")
    ApiResponse<Object> missing() {
        throw ApiException.notFound("Nothing here");
    }

    @PostMapping("/validate")
    ApiResponse<Body> validate(@Valid @RequestBody Body body) {
        return ApiResponse.ok(body);
    }

    @GetMapping("/param")
    ApiResponse<Integer> param(@org.springframework.web.bind.annotation.RequestParam int page) {
        return ApiResponse.ok(page);
    }

    @GetMapping("/boom")
    ApiResponse<Object> boom() {
        throw new IllegalStateException("secret detail");
    }

    @GetMapping("/page")
    ApiResponse<List<String>> page() {
        return ApiResponse.page(new PageImpl<>(List.of("x"), PageRequest.of(0, 20), 41));
    }
}
