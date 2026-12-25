package com.doubleclick.marktinhome.cart;

import com.doubleclick.marktinhome.cart.dto.*;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

    private final CartService cart;

    public CartController(CartService cart) {
        this.cart = cart;
    }

    @GetMapping
    public ApiResponse<CartDto> get(@AuthenticationPrincipal CurrentUser me) {
        return ApiResponse.ok(cart.get(me.id()));
    }

    @PostMapping
    public ApiResponse<CartDto> add(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody AddToCartRequest req) {
        return ApiResponse.ok(cart.add(me.id(), req));
    }

    @PutMapping("/{itemId}")
    public ApiResponse<CartDto> update(@AuthenticationPrincipal CurrentUser me, @PathVariable long itemId,
                                       @Valid @RequestBody UpdateCartRequest req) {
        return ApiResponse.ok(cart.update(me.id(), itemId, req.quantity()));
    }

    @DeleteMapping("/{itemId}")
    public ApiResponse<CartDto> remove(@AuthenticationPrincipal CurrentUser me, @PathVariable long itemId) {
        return ApiResponse.ok(cart.remove(me.id(), itemId));
    }
}
