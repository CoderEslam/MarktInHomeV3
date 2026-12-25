package com.doubleclick.marktinhome.order;

import com.doubleclick.marktinhome.notification.Push;
import com.doubleclick.marktinhome.notification.PushService;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.RoundingMode;
import java.util.Map;

/** Sends order pushes only after the order transaction committed, off the request thread. */
@Component
public class OrderPushListener {

    private static final Logger log = LoggerFactory.getLogger(OrderPushListener.class);

    private final OrderRepository orders;
    private final UserRepository users;
    private final PushService push;

    public OrderPushListener(OrderRepository orders, UserRepository users, PushService push) {
        this.orders = orders;
        this.users = users;
        this.push = push;
    }

    @Async("pushExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPlaced(OrderPlacedEvent event) {
        try {
            Order o = orders.findById(event.orderId()).orElse(null);
            if (o == null) return;
            String buyer = name(o.getBuyerId(), "Someone");
            push.sendToUser(o.getSellerId(), new Push("ORDER", "New order",
                    buyer + " placed an order of " + o.getTotal().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                    Map.of("category", "ORDER", "action", "new_order", "order_id", String.valueOf(o.getId()),
                            "status", o.getStatus().name()),
                    "orders"));
        } catch (Exception e) {
            log.warn("Order placed push failed for order {}: {}: {}", event.orderId(), e.getClass().getSimpleName(), e.getMessage());
        }
    }

    @Async("pushExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDecided(OrderDecidedEvent event) {
        try {
            Order o = orders.findById(event.orderId()).orElse(null);
            if (o == null) return;
            boolean accepted = o.getStatus() == OrderStatus.ACCEPTED;
            String seller = name(o.getSellerId(), "the seller");
            push.sendToUser(o.getBuyerId(), new Push("ORDER", accepted ? "Order accepted" : "Order cancelled",
                    "Your order #" + o.getId() + " was " + (accepted ? "accepted" : "cancelled") + " by " + seller + ".",
                    Map.of("category", "ORDER", "action", "order_status", "order_id", String.valueOf(o.getId()),
                            "status", o.getStatus().name()),
                    "orders"));
        } catch (Exception e) {
            log.warn("Order decided push failed for order {}: {}: {}", event.orderId(), e.getClass().getSimpleName(), e.getMessage());
        }
    }

    private String name(Long userId, String fallback) {
        return users.findById(userId).map(User::getName).filter(n -> !n.isBlank()).orElse(fallback);
    }
}
