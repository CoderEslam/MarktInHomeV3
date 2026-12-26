package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.MyProductDto;
import com.doubleclick.marktinhome.catalog.dto.ProductDetailDto;
import com.doubleclick.marktinhome.catalog.dto.ProductRequest;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.common.Paging;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
public class SellerProductController {

    private final SellerProductService service;

    public SellerProductController(SellerProductService service) {
        this.service = service;
    }

    @PostMapping
    public ApiResponse<ProductDetailDto> create(@AuthenticationPrincipal CurrentUser me,
                                                @Valid @RequestBody ProductRequest body) {
        return ApiResponse.ok(service.create(me.id(), body));
    }

    @PutMapping("/{id}")
    public ApiResponse<ProductDetailDto> update(@AuthenticationPrincipal CurrentUser me, @PathVariable long id,
                                                @Valid @RequestBody ProductRequest body) {
        return ApiResponse.ok(service.update(me.id(), id, body));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Object> delete(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        service.delete(me.id(), id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/mine")
    public ApiResponse<List<MyProductDto>> mine(@AuthenticationPrincipal CurrentUser me,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(service.mine(me.id(), Paging.of(page, perPage)));
    }
}
