package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.ProductSummaryDto;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/favorites")
public class FavoriteController {

    private final ProductService products;
    private final FavoriteRepository favorites;

    public FavoriteController(ProductService products, FavoriteRepository favorites) {
        this.products = products;
        this.favorites = favorites;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponse<List<ProductSummaryDto>> list(@AuthenticationPrincipal CurrentUser me) {
        return ApiResponse.ok(products.liveSummaries(favorites.findProductIdsNewestFirst(me.id())));
    }

    @PostMapping("/{productId}")
    @Transactional
    public ApiResponse<Object> add(@AuthenticationPrincipal CurrentUser me, @PathVariable long productId) {
        Product p = products.find(String.valueOf(productId));
        favorites.insertIfAbsent(me.id(), p.getId());
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{productId}")
    @Transactional
    public ApiResponse<Object> remove(@AuthenticationPrincipal CurrentUser me, @PathVariable long productId) {
        products.find(String.valueOf(productId));
        favorites.remove(me.id(), productId);
        return ApiResponse.ok(null);
    }
}
