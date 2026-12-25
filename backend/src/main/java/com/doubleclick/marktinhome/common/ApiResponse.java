package com.doubleclick.marktinhome.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.data.domain.Page;

import java.util.List;

public record ApiResponse<T>(
        String status,
        T data,
        String message,
        @JsonInclude(JsonInclude.Include.NON_NULL) PageMeta meta) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>("success", data, "", null);
    }

    public static <T> ApiResponse<List<T>> page(Page<T> page) {
        PageMeta meta = new PageMeta(
                page.getNumber() + 1,
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
        return new ApiResponse<>("success", page.getContent(), "", meta);
    }

    public static ApiResponse<Object> error(String message, Object data) {
        return new ApiResponse<>("error", data, message, null);
    }
}
