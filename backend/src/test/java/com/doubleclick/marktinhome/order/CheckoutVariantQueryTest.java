package com.doubleclick.marktinhome.order;

import com.doubleclick.marktinhome.catalog.ChildCategory;
import com.doubleclick.marktinhome.catalog.Product;
import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.TestData;
import com.doubleclick.marktinhome.user.UserRepository;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector="
        + "com.doubleclick.marktinhome.order.CheckoutVariantQueryTest$VariantQueryCounter")
class CheckoutVariantQueryTest extends ApiTestBase {

    /** Counts the SQL statements that read product_colors or product_sizes. */
    public static class VariantQueryCounter implements StatementInspector {
        static final AtomicInteger COUNT = new AtomicInteger();

        @Override
        public String inspect(String sql) {
            String s = sql.toLowerCase();
            if (s.startsWith("select") && (s.contains("product_colors") || s.contains("product_sizes"))) {
                COUNT.incrementAndGet();
            }
            return sql;
        }
    }

    @Autowired TestData data;
    @Autowired UserRepository users;

    private static final String CHECKOUT = "{\"recipientName\":\"Ann\",\"phone\":\"0100\",\"address\":\"Street 1\"}";

    private int variantSelectsDuringCheckout(String buyer, int lines, ChildCategory cat, String sellerEmail)
            throws Exception {
        for (int i = 0; i < lines; i++) {
            Product p = data.product(users.findByEmailIgnoreCase(sellerEmail).orElseThrow(), cat,
                    "Shirt" + lines + "-" + i, "10.00", 0);
            data.colorAndSize(p, "Red", "#f00", "M");
            mvc.perform(post("/api/v1/cart").with(auth(buyer)).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"productId\":" + p.getId() + ",\"quantity\":1,\"color\":\"Red\",\"size\":\"M\"}"))
                    .andExpect(status().isOk());
        }
        VariantQueryCounter.COUNT.set(0);
        mvc.perform(post("/api/v1/orders/checkout").with(auth(buyer)).contentType(MediaType.APPLICATION_JSON)
                .content(CHECKOUT)).andExpect(status().isOk());
        return VariantQueryCounter.COUNT.get();
    }

    @Test
    void variantCheckQueryCountIsConstant() throws Exception {
        register("a@x.com");
        String buyer = register("buyer@x.com");
        ChildCategory cat = data.child(data.parent("P", 1), "C");

        int one = variantSelectsDuringCheckout(buyer, 1, cat, "a@x.com");
        int four = variantSelectsDuringCheckout(buyer, 4, cat, "a@x.com");

        assertTrue(one <= 2, "1 line: " + one + " variant selects");
        assertTrue(four <= 2, "4 lines: " + four + " variant selects");
    }
}
