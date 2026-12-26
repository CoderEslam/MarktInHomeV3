package com.doubleclick.marktinhome.order;

import com.doubleclick.marktinhome.cart.CartItem;
import com.doubleclick.marktinhome.cart.CartItemRepository;
import com.doubleclick.marktinhome.catalog.Product;
import com.doubleclick.marktinhome.catalog.ProductColorRepository;
import com.doubleclick.marktinhome.catalog.ProductRepository;
import com.doubleclick.marktinhome.catalog.ProductSizeRepository;
import com.doubleclick.marktinhome.catalog.ProductService;
import com.doubleclick.marktinhome.catalog.dto.ProductSummaryDto;
import com.doubleclick.marktinhome.catalog.dto.UserRef;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.order.dto.CheckoutRequest;
import com.doubleclick.marktinhome.order.dto.OrderDto;
import com.doubleclick.marktinhome.order.dto.OrderItemDto;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999.99");

    private final ProductColorRepository colors;
    private final ProductSizeRepository sizes;
    private final OrderRepository orders;
    private final OrderItemRepository orderItems;
    private final CartItemRepository cartItems;
    private final ProductRepository products;
    private final ProductService productService;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public OrderService(OrderRepository orders, OrderItemRepository orderItems, CartItemRepository cartItems,
                        ProductRepository products, ProductService productService, UserRepository users,
                        ApplicationEventPublisher events,
                        ProductColorRepository colors, ProductSizeRepository sizes) {
        this.colors = colors;
        this.sizes = sizes;
        this.orders = orders;
        this.orderItems = orderItems;
        this.cartItems = cartItems;
        this.products = products;
        this.productService = productService;
        this.users = users;
        this.events = events;
    }

    @Transactional
    public List<OrderDto> checkout(long buyerId, CheckoutRequest req) {
        if ((req.latitude() == null) != (req.longitude() == null)) {
            throw ApiException.unprocessable("latitude", "Latitude and longitude must be provided together.");
        }
        if (req.latitude() != null && (req.latitude() < -90 || req.latitude() > 90 || req.latitude().isNaN())) {
            throw ApiException.unprocessable("latitude", "Latitude must be between -90 and 90.");
        }
        if (req.longitude() != null && (req.longitude() < -180 || req.longitude() > 180 || req.longitude().isNaN())) {
            throw ApiException.unprocessable("longitude", "Longitude must be between -180 and 180.");
        }

        // Row-locks the buyer's cart so a double-submitted checkout serialises; the loser sees an empty cart.
        List<CartItem> lines = cartItems.lockForUser(buyerId);
        List<Long> lockedIds = lines.stream().map(CartItem::getId).toList();
        Map<Long, Product> byId = products.findAllById(
                        lines.stream().map(CartItem::getProductId).distinct().toList())
                .stream().collect(Collectors.toMap(Product::getId, Function.identity()));
        lines = lines.stream().filter(l -> byId.containsKey(l.getProductId())).toList();
        if (lines.stream().anyMatch(l -> byId.get(l.getProductId()).getDeletedAt() != null)) {
            throw ApiException.conflict("A product in your cart is no longer for sale.");
        }
        if (lines.isEmpty()) {
            throw ApiException.unprocessable("cart", "Your cart is empty.");
        }

        Map<Long, List<CartItem>> bySeller = new LinkedHashMap<>();
        for (CartItem l : lines) {
            Long seller = byId.get(l.getProductId()).getSellerId();
            if (seller == null) {
                throw ApiException.unprocessable("cart", "Some products in your cart are no longer available.");
            }
            bySeller.computeIfAbsent(seller, k -> new ArrayList<>()).add(l);
        }

        requireVariantsStillOffered(lines, byId);

        List<Order> placed = new ArrayList<>();
        List<OrderItem> allItems = new ArrayList<>();
        for (Map.Entry<Long, List<CartItem>> e : bySeller.entrySet()) {
            Order o = new Order();
            o.setBuyerId(buyerId);
            o.setSellerId(e.getKey());
            o.setRecipientName(req.recipientName().trim());
            o.setPhone(req.phone().trim());
            o.setAltPhone(req.altPhone() == null || req.altPhone().isBlank() ? null : req.altPhone().trim());
            o.setAddress(req.address().trim());
            o.setLatitude(req.latitude());
            o.setLongitude(req.longitude());
            BigDecimal total = BigDecimal.ZERO;
            for (CartItem l : e.getValue()) {
                total = total.add(byId.get(l.getProductId()).getPrice().multiply(BigDecimal.valueOf(l.getQuantity())));
            }
            total = total.setScale(2, RoundingMode.HALF_UP);
            if (total.compareTo(MAX_TOTAL) > 0) { // orders.total is NUMERIC(12,2)
                throw ApiException.unprocessable("cart", "This order is too large. Lower the quantities and try again.");
            }
            o.setTotal(total);
            o = orders.save(o);
            for (CartItem l : e.getValue()) {
                BigDecimal unit = byId.get(l.getProductId()).getPrice().setScale(2, RoundingMode.HALF_UP);
                allItems.add(orderItems.save(new OrderItem(o.getId(), l.getProductId(), l.getQuantity(), unit,
                        l.getColor(), l.getSize())));
            }
            placed.add(o);
        }
        cartItems.deleteByIdIn(lockedIds);
        orders.flush();
        placed.forEach(o -> events.publishEvent(new OrderPlacedEvent(o.getId())));
        return toDtos(placed, allItems);
    }

    /** A product edit may have removed a colour or size that a cart line still names. */
    private void requireVariantsStillOffered(List<CartItem> lines, Map<Long, Product> byId) {
        Set<Long> colorIds = new HashSet<>();
        Set<Long> sizeIds = new HashSet<>();
        for (CartItem l : lines) {
            if (l.getColor() != null && !l.getColor().isEmpty()) colorIds.add(l.getProductId());
            if (l.getSize() != null && !l.getSize().isEmpty()) sizeIds.add(l.getProductId());
        }
        Map<Long, Set<String>> colorNames = new HashMap<>();
        if (!colorIds.isEmpty()) {
            for (var c : colors.findByProductIdIn(colorIds)) {
                colorNames.computeIfAbsent(c.getProductId(), k -> new HashSet<>()).add(c.getName());
            }
        }
        Map<Long, Set<String>> sizeLabels = new HashMap<>();
        if (!sizeIds.isEmpty()) {
            for (var z : sizes.findByProductIdIn(sizeIds)) {
                sizeLabels.computeIfAbsent(z.getProductId(), k -> new HashSet<>()).add(z.getLabel());
            }
        }
        for (CartItem l : lines) {
            Long pid = l.getProductId();
            boolean stale = (colorIds.contains(pid) && l.getColor() != null && !l.getColor().isEmpty()
                    && !colorNames.getOrDefault(pid, Set.of()).contains(l.getColor()))
                    || (sizeIds.contains(pid) && l.getSize() != null && !l.getSize().isEmpty()
                    && !sizeLabels.getOrDefault(pid, Set.of()).contains(l.getSize()));
            if (stale) {
                throw ApiException.unprocessable("cart", byId.get(pid).getName()
                        + " is no longer available in that colour or size. Remove it from your cart and add it again.");
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<OrderDto> mine(long buyerId, Pageable pageable) {
        return toPage(orders.findByBuyerIdOrderByCreatedAtDescIdDesc(buyerId, pageable));
    }

    @Transactional(readOnly = true)
    public Page<OrderDto> incoming(long sellerId, String status, Pageable pageable) {
        if (status == null || status.isBlank()) {
            return toPage(orders.findBySellerIdOrderByCreatedAtDescIdDesc(sellerId, pageable));
        }
        OrderStatus s;
        try {
            s = OrderStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw ApiException.unprocessable("status", "Status must be PENDING, ACCEPTED or CANCELLED.");
        }
        return toPage(orders.findBySellerIdAndStatusOrderByCreatedAtDescIdDesc(sellerId, s, pageable));
    }

    @Transactional
    public OrderDto decide(long sellerId, long orderId, OrderStatus target) {
        Order o = orders.lockById(orderId).orElse(null);
        if (o == null || !o.getSellerId().equals(sellerId)) {
            throw ApiException.notFound("Order not found.");
        }
        if (o.getStatus() != OrderStatus.PENDING) {
            throw ApiException.conflict("This order was already handled.");
        }
        o.setStatus(target);
        o.setDecidedAt(Timestamps.now());
        orders.saveAndFlush(o);
        events.publishEvent(new OrderDecidedEvent(o.getId()));
        return toDtos(List.of(o), orderItems.findByOrderIdInOrderByIdAsc(List.of(o.getId()))).get(0);
    }

    private Page<OrderDto> toPage(Page<Order> page) {
        List<Order> content = page.getContent();
        if (content.isEmpty()) return page.map(o -> null);
        List<OrderItem> items = orderItems.findByOrderIdInOrderByIdAsc(content.stream().map(Order::getId).toList());
        List<OrderDto> dtos = toDtos(content, items);
        return new org.springframework.data.domain.PageImpl<>(dtos, page.getPageable(), page.getTotalElements());
    }

    /** Builds DTOs with one query for users, one for products and one for images. */
    private List<OrderDto> toDtos(List<Order> list, List<OrderItem> items) {
        Set<Long> userIds = new HashSet<>();
        list.forEach(o -> { userIds.add(o.getBuyerId()); userIds.add(o.getSellerId()); });
        Map<Long, UserRef> refs = new HashMap<>();
        for (User u : users.findAllById(userIds)) {
            refs.put(u.getId(), new UserRef(u.getId(), u.getName(), u.getImageUrl()));
        }
        List<Long> productIds = items.stream().map(OrderItem::getProductId).distinct().toList();
        Map<Long, ProductSummaryDto> summaries = productService.summaries(productIds).stream()
                .collect(Collectors.toMap(ProductSummaryDto::id, Function.identity()));
        Map<Long, List<OrderItemDto>> byOrder = new HashMap<>();
        for (OrderItem i : items) {
            ProductSummaryDto s = summaries.get(i.getProductId());
            BigDecimal line = i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())).setScale(2, RoundingMode.HALF_UP);
            byOrder.computeIfAbsent(i.getOrderId(), k -> new ArrayList<>()).add(new OrderItemDto(
                    i.getProductId(), s == null ? null : s.name(), s == null ? null : s.imageUrl(), i.getQuantity(),
                    i.getUnitPrice(), i.getColor(), i.getSize(), line));
        }
        return list.stream().map(o -> new OrderDto(o.getId(), o.getStatus().name(),
                refs.get(o.getBuyerId()), refs.get(o.getSellerId()), o.getRecipientName(), o.getPhone(),
                o.getAltPhone(), o.getAddress(), o.getLatitude(), o.getLongitude(), o.getTotal(),
                Timestamps.format(o.getCreatedAt()), Timestamps.format(o.getDecidedAt()),
                byOrder.getOrDefault(o.getId(), List.of()))).toList();
    }
}
