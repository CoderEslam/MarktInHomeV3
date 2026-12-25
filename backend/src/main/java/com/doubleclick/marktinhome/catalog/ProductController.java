package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.*;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.common.Paging;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService products;
    private final RecentSearchService recentSearches;
    private final RatingService ratings;
    private final CommentService comments;

    public ProductController(ProductService products, RecentSearchService recentSearches,
                             RatingService ratings, CommentService comments) {
        this.products = products;
        this.recentSearches = recentSearches;
        this.ratings = ratings;
        this.comments = comments;
    }

    @GetMapping
    public ApiResponse<List<ProductSummaryDto>> list(
            @AuthenticationPrincipal CurrentUser me,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long parentCategoryId,
            @RequestParam(required = false) Long childCategoryId,
            @RequestParam(required = false) Long trademarkId,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int perPage) {
        ProductQuery q = ProductQuery.of(query, parentCategoryId, childCategoryId, trademarkId, sort);
        var result = products.search(q, Paging.of(page, perPage));
        if (page == 1 && q.query() != null && me != null) {
            recentSearches.record(me.id(), q.query());
        }
        return ApiResponse.page(result);
    }

    @GetMapping("/{id}")
    public ApiResponse<ProductDetailDto> detail(@AuthenticationPrincipal CurrentUser me, @PathVariable String id) {
        return ApiResponse.ok(products.detail(id, me == null ? null : me.id()));
    }

    @PostMapping("/{id}/rating")
    public ApiResponse<RatingDto> rate(@AuthenticationPrincipal CurrentUser me, @PathVariable String id,
                                       @Valid @RequestBody RateRequest body) {
        return ApiResponse.ok(ratings.rate(id, me.id(), body.stars()));
    }

    @GetMapping("/{id}/comments")
    public ApiResponse<List<CommentDto>> comments(@PathVariable String id,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(comments.list(id, Paging.of(page, perPage)));
    }

    @PostMapping("/{id}/comments")
    public ApiResponse<CommentDto> addComment(@AuthenticationPrincipal CurrentUser me, @PathVariable String id,
                                              @Valid @RequestBody CommentRequest body) {
        return ApiResponse.ok(comments.add(id, me.id(), body.body()));
    }
}
