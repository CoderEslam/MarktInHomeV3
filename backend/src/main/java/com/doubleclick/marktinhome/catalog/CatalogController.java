package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.*;
import com.doubleclick.marktinhome.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/categories")
    public ApiResponse<List<ParentCategoryDto>> categories() {
        return ApiResponse.ok(catalog.categories());
    }

    @GetMapping("/trademarks")
    public ApiResponse<List<TrademarkDto>> trademarks() {
        return ApiResponse.ok(catalog.trademarks());
    }

    @GetMapping("/ads")
    public ApiResponse<List<AdDto>> ads() {
        return ApiResponse.ok(catalog.ads());
    }
}
