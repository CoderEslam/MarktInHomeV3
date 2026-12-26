package com.doubleclick.marktinhome.cart;

import com.doubleclick.marktinhome.cart.dto.*;
import com.doubleclick.marktinhome.catalog.*;
import com.doubleclick.marktinhome.catalog.dto.ProductSummaryDto;
import com.doubleclick.marktinhome.common.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CartService {

    private final CartItemRepository items;
    private final ProductService products;
    private final ProductRepository productRows;
    private final ProductColorRepository colors;
    private final ProductSizeRepository sizes;

    public CartService(CartItemRepository items, ProductService products, ProductRepository productRows, ProductColorRepository colors,
                       ProductSizeRepository sizes) {
        this.items = items;
        this.products = products;
        this.productRows = productRows;
        this.colors = colors;
        this.sizes = sizes;
    }

    @Transactional(readOnly = true)
    public CartDto get(long userId) {
        return build(items.findByUserIdOrderByCreatedAtAscIdAsc(userId));
    }

    @Transactional
    public CartDto add(long userId, AddToCartRequest req) {
        Product p = products.find(String.valueOf(req.productId()));
        if (p.getSellerId() != null && p.getSellerId() == userId) {
            throw ApiException.unprocessable("productId", "You can't buy your own product.");
        }
        String color = req.color() == null ? "" : req.color();
        String size = req.size() == null ? "" : req.size();
        List<ProductColor> offeredColors = colors.findByProductIdOrderByPositionAscIdAsc(p.getId());
        if (!offeredColors.isEmpty() && offeredColors.stream().noneMatch(c -> c.getName().equals(color))) {
            throw ApiException.unprocessable("color", "This color is not available for the product.");
        }
        List<ProductSize> offeredSizes = sizes.findByProductIdOrderByPositionAscIdAsc(p.getId());
        if (!offeredSizes.isEmpty() && offeredSizes.stream().noneMatch(s -> s.getLabel().equals(size))) {
            throw ApiException.unprocessable("size", "This size is not available for the product.");
        }
        // Serialises with a seller's delete: if the delete committed first this finds nothing.
        productRows.lockLiveShared(p.getId()).orElseThrow(() -> ApiException.notFound("Product not found."));
        items.upsert(userId, p.getId(), req.quantity(), color, size);
        return get(userId);
    }

    @Transactional
    public CartDto update(long userId, long itemId, int quantity) {
        CartItem item = items.findByIdAndUserId(itemId, userId)
                .orElseThrow(() -> ApiException.notFound("Cart item not found."));
        item.setQuantity(quantity);
        items.save(item);
        items.flush();
        return get(userId);
    }

    @Transactional
    public CartDto remove(long userId, long itemId) {
        CartItem item = items.findByIdAndUserId(itemId, userId)
                .orElseThrow(() -> ApiException.notFound("Cart item not found."));
        items.delete(item);
        items.flush();
        return get(userId);
    }

    private CartDto build(List<CartItem> list) {
        List<Long> ids = list.stream().map(CartItem::getProductId).distinct().toList();
        Map<Long, ProductSummaryDto> byId = products.liveSummaries(ids).stream()
                .collect(Collectors.toMap(ProductSummaryDto::id, Function.identity()));
        List<CartItemDto> dtos = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        int count = 0;
        for (CartItem c : list) {
            ProductSummaryDto s = byId.get(c.getProductId());
            if (s == null) continue;
            BigDecimal line = s.price().multiply(BigDecimal.valueOf(c.getQuantity()));
            dtos.add(new CartItemDto(c.getId(), s, c.getQuantity(), c.getColor(), c.getSize(), line));
            total = total.add(line);
            count += c.getQuantity();
        }
        return new CartDto(dtos, total, count);
    }
}
