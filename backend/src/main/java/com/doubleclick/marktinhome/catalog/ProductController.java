package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.ProductDetailDto;
import com.doubleclick.marktinhome.catalog.dto.ProductSummaryDto;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.common.Paging;
import com.doubleclick.marktinhome.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService products;
    private final RecentSearchService recentSearches;

    public ProductController(ProductService products, RecentSearchService recentSearches) {
        this.products = products;
        this.recentSearches = recentSearches;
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
        if (q.query() != null && me != null) {
            recentSearches.record(me.id(), q.query());
        }
        return ApiResponse.page(result);
    }

    @GetMapping("/{id}")
    public ApiResponse<ProductDetailDto> detail(@AuthenticationPrincipal CurrentUser me, @PathVariable String id) {
        return ApiResponse.ok(products.detail(id, me == null ? null : me.id()));
    }
}
