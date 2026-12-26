package com.doubleclick.marktinhome.dev;

import com.doubleclick.marktinhome.catalog.Product;
import com.doubleclick.marktinhome.catalog.ProductRepository;
import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.order.*;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/** Gives the demo seller 40 accepted orders over the last 14 months so the dashboard has data. */
@Component
@Profile("dev & !import")
@Order(3)
public class DevSalesSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevSalesSeeder.class);
    private static final int ORDERS = 40;

    private final UserRepository users;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final OrderItemRepository orderItems;
    private final TransactionTemplate tx;

    public DevSalesSeeder(UserRepository users, ProductRepository products, OrderRepository orders,
                          OrderItemRepository orderItems, TransactionTemplate tx) {
        this.users = users;
        this.products = products;
        this.orders = orders;
        this.orderItems = orderItems;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            Optional<User> seller = users.findByEmailIgnoreCase("seller@marktinhome.local");
            Optional<User> buyer = users.findByEmailIgnoreCase("buyer@marktinhome.local");
            if (seller.isEmpty() || buyer.isEmpty()) {
                log.info("Dev sales not seeded: the seller or buyer demo user is missing.");
                return;
            }
            if (orders.findBySellerIdAndStatusOrderByCreatedAtDescIdDesc(
                    seller.get().getId(), OrderStatus.ACCEPTED, Pageable.ofSize(1)).hasContent()) {
                return;
            }
            List<Product> mine = products.findBySellerIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(
                    seller.get().getId(), Pageable.ofSize(100)).getContent();
            if (mine.isEmpty()) {
                log.info("Dev sales not seeded: the seller has no products.");
                return;
            }
            tx.executeWithoutResult(s -> seed(seller.get(), buyer.get(), mine));
        } catch (RuntimeException e) {
            log.warn("Dev sales could not be seeded: {}", e.toString());
        }
    }

    private void seed(User seller, User buyer, List<Product> mine) {
        Random random = new Random(42);
        Instant now = Timestamps.now();
        long spanSeconds = 14L * 30 * 24 * 3600;
        for (int n = 1; n <= ORDERS; n++) {
            Instant created = now.minusSeconds((long) (random.nextDouble() * spanSeconds));
            com.doubleclick.marktinhome.order.Order o = new com.doubleclick.marktinhome.order.Order();
            o.setBuyerId(buyer.getId());
            o.setSellerId(seller.getId());
            o.setStatus(OrderStatus.ACCEPTED);
            o.setRecipientName("Sample Buyer");
            o.setPhone("01000000000");
            o.setAddress("Sample street " + n);
            o.setLatitude(30.00 + random.nextDouble() * 0.10);
            o.setLongitude(31.20 + random.nextDouble() * 0.15);
            o.setCreatedAt(created);
            o.setDecidedAt(created.plusSeconds(600 + random.nextInt(3000)));
            int lines = 1 + random.nextInt(2);
            BigDecimal total = BigDecimal.ZERO;
            int[] qty = new int[lines];
            Product[] picked = new Product[lines];
            for (int k = 0; k < lines; k++) {
                picked[k] = mine.get(random.nextInt(mine.size()));
                qty[k] = 1 + random.nextInt(3);
                total = total.add(picked[k].getPrice().multiply(BigDecimal.valueOf(qty[k])));
            }
            o.setTotal(total.setScale(2, RoundingMode.HALF_UP));
            o = orders.save(o);
            for (int k = 0; k < lines; k++) {
                orderItems.save(new OrderItem(o.getId(), picked[k].getId(), qty[k],
                        picked[k].getPrice().setScale(2, RoundingMode.HALF_UP), "", ""));
            }
        }
        log.info("Dev sales seeded: {} accepted orders for seller@marktinhome.local", ORDERS);
    }
}
