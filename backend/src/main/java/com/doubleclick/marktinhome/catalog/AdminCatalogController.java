package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.*;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminCatalogController {

    private final AdminCatalogService admin;

    public AdminCatalogController(AdminCatalogService admin) {
        this.admin = admin;
    }

    @PostMapping("/categories")
    public ApiResponse<ParentCategoryDto> createCategory(@AuthenticationPrincipal CurrentUser me,
                                                         @Valid @RequestBody CategoryRequest req) {
        return ApiResponse.ok(admin.createCategory(me.id(), req));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<ParentCategoryDto> updateCategory(@AuthenticationPrincipal CurrentUser me,
                                                         @PathVariable long id, @Valid @RequestBody CategoryRequest req) {
        return ApiResponse.ok(admin.updateCategory(me.id(), id, req));
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Object> deleteCategory(@PathVariable long id) {
        admin.deleteCategory(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/child-categories")
    public ApiResponse<ChildCategoryDto> createChild(@AuthenticationPrincipal CurrentUser me,
                                                     @Valid @RequestBody ChildCategoryRequest req) {
        return ApiResponse.ok(admin.createChild(me.id(), req));
    }

    @PutMapping("/child-categories/{id}")
    public ApiResponse<ChildCategoryDto> updateChild(@AuthenticationPrincipal CurrentUser me,
                                                     @PathVariable long id, @Valid @RequestBody ChildCategoryRequest req) {
        return ApiResponse.ok(admin.updateChild(me.id(), id, req));
    }

    @DeleteMapping("/child-categories/{id}")
    public ApiResponse<Object> deleteChild(@PathVariable long id) {
        admin.deleteChild(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/trademarks")
    public ApiResponse<TrademarkDto> createTrademark(@AuthenticationPrincipal CurrentUser me,
                                                     @Valid @RequestBody TrademarkRequest req) {
        return ApiResponse.ok(admin.createTrademark(me.id(), req));
    }

    @PutMapping("/trademarks/{id}")
    public ApiResponse<TrademarkDto> updateTrademark(@AuthenticationPrincipal CurrentUser me,
                                                     @PathVariable long id, @Valid @RequestBody TrademarkRequest req) {
        return ApiResponse.ok(admin.updateTrademark(me.id(), id, req));
    }

    @DeleteMapping("/trademarks/{id}")
    public ApiResponse<Object> deleteTrademark(@PathVariable long id) {
        admin.deleteTrademark(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/ads")
    public ApiResponse<AdDto> createAd(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody AdRequest req) {
        return ApiResponse.ok(admin.createAd(me.id(), req));
    }

    @PutMapping("/ads/{id}")
    public ApiResponse<AdDto> updateAd(@AuthenticationPrincipal CurrentUser me, @PathVariable long id,
                                       @Valid @RequestBody AdRequest req) {
        return ApiResponse.ok(admin.updateAd(me.id(), id, req));
    }

    @DeleteMapping("/ads/{id}")
    public ApiResponse<Object> deleteAd(@PathVariable long id) {
        admin.deleteAd(id);
        return ApiResponse.ok(null);
    }
}
