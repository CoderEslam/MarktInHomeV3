package com.doubleclick.marktinhome.order;

import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.common.Paging;
import com.doubleclick.marktinhome.order.dto.CheckoutRequest;
import com.doubleclick.marktinhome.order.dto.OrderDto;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping("/checkout")
    public ApiResponse<List<OrderDto>> checkout(@AuthenticationPrincipal CurrentUser me,
                                                @Valid @RequestBody CheckoutRequest req) {
        return ApiResponse.ok(orders.checkout(me.id(), req));
    }

    @GetMapping("/mine")
    public ApiResponse<List<OrderDto>> mine(@AuthenticationPrincipal CurrentUser me,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(orders.mine(me.id(), Paging.of(page, perPage)));
    }

    @GetMapping("/incoming")
    public ApiResponse<List<OrderDto>> incoming(@AuthenticationPrincipal CurrentUser me,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(orders.incoming(me.id(), status, Paging.of(page, perPage)));
    }

    @PostMapping("/{id}/accept")
    public ApiResponse<OrderDto> accept(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        return ApiResponse.ok(orders.decide(me.id(), id, OrderStatus.ACCEPTED));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<OrderDto> cancel(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        return ApiResponse.ok(orders.decide(me.id(), id, OrderStatus.CANCELLED));
    }
}
