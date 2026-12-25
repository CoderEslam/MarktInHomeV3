package com.doubleclick.marktinhome.notification;

import com.doubleclick.marktinhome.catalog.ChildCategory;
import com.doubleclick.marktinhome.catalog.Product;
import com.doubleclick.marktinhome.order.OrderPlacedEvent;
import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.FakePushSender;
import com.doubleclick.marktinhome.support.TestData;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class PushIT extends ApiTestBase {

    private static final String CHECKOUT = "{\"recipientName\":\"Ann\",\"phone\":\"0100\",\"address\":\"Street 1\"}";

    @Autowired FakePushSender fake;
    @Autowired TestData data;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired PushService pushService;
    @Autowired ApplicationEventPublisher publisher;
    @Autowired TransactionTemplate tx;

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private void registerDevice(String token, String device) throws Exception {
        mvc.perform(post("/api/v1/me/devices").with(auth(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + device + "\",\"platform\":\"android\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    private long placeOrder(String sellerEmail, String buyerToken) throws Exception {
        ChildCategory cat = data.child(data.parent("P", 1), "C");
        Product p = data.product(users.findByEmailIgnoreCase(sellerEmail).orElseThrow(), cat, "Item", "12.50", 0);
        mvc.perform(post("/api/v1/cart").with(auth(buyerToken)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + p.getId() + ",\"quantity\":2}"))
                .andExpect(status().isOk());
        String res = mvc.perform(post("/api/v1/orders/checkout").with(auth(buyerToken))
                        .contentType(MediaType.APPLICATION_JSON).content(CHECKOUT))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("data").get(0).get("id").asLong();
    }

    @Test
    void deviceRegistrationUpsertsAndMovesBetweenUsers() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        registerDevice(a, "t1");
        registerDevice(a, "t1");
        assertEquals(1, jdbc.queryForObject("select count(*) from device_tokens", Integer.class));
        assertEquals(id("a@x.com"), jdbc.queryForObject("select user_id from device_tokens where token='t1'", Long.class));
        registerDevice(b, "t1");
        assertEquals(1, jdbc.queryForObject("select count(*) from device_tokens", Integer.class));
        assertEquals(id("b@x.com"), jdbc.queryForObject("select user_id from device_tokens where token='t1'", Long.class));
    }

    @Test
    void sellerGetsPushWhenOrderPlaced() throws Exception {
        String seller = register("seller@x.com");
        String buyer = register("buyer@x.com");
        registerDevice(seller, "s-tok");
        long orderId = placeOrder("seller@x.com", buyer);

        await().atMost(Duration.ofSeconds(5)).until(() -> !fake.sent().isEmpty());
        FakePushSender.Sent s = fake.sent().get(0);
        assertEquals(List.of("s-tok"), s.tokens());
        assertEquals("new_order", s.push().data().get("action"));
        assertEquals(String.valueOf(orderId), s.push().data().get("order_id"));
        assertEquals("PENDING", s.push().data().get("status"));
        assertEquals("orders", s.push().channelId());
        assertEquals("New order", s.push().title());
        assertEquals("Test User placed an order of 25.00", s.push().body());
        assertTrue(s.threadName().startsWith("push-"), s.threadName());
    }

    @Test
    void buyerGetsPushWhenOrderAccepted() throws Exception {
        String seller = register("seller@x.com");
        String buyer = register("buyer@x.com");
        registerDevice(buyer, "b-tok");
        long orderId = placeOrder("seller@x.com", buyer);
        mvc.perform(post("/api/v1/orders/" + orderId + "/accept").with(auth(seller))).andExpect(status().isOk());

        await().atMost(Duration.ofSeconds(5)).until(() -> !fake.sent().isEmpty());
        FakePushSender.Sent s = fake.sent().get(0);
        assertEquals(List.of("b-tok"), s.tokens());
        assertEquals("ACCEPTED", s.push().data().get("status"));
        assertEquals("order_status", s.push().data().get("action"));
        assertEquals("Order accepted", s.push().title());
        assertEquals("Your order #" + orderId + " was accepted by Test User.", s.push().body());
    }

    @Test
    void pushFailureDoesNotFailAccept() throws Exception {
        String seller = register("seller@x.com");
        String buyer = register("buyer@x.com");
        registerDevice(buyer, "b-tok");
        long orderId = placeOrder("seller@x.com", buyer);
        fake.clear();
        fake.failWith(true);
        mvc.perform(post("/api/v1/orders/" + orderId + "/accept").with(auth(seller)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));
        await().atMost(Duration.ofSeconds(5)).until(() -> !fake.sent().isEmpty());
    }

    @Test
    void listenerIgnoresRolledBackTransaction() throws Exception {
        String seller = register("seller@x.com");
        String buyer = register("buyer@x.com");
        registerDevice(seller, "s-tok");
        long orderId = placeOrder("seller@x.com", buyer);
        await().atMost(Duration.ofSeconds(5)).until(() -> !fake.sent().isEmpty());
        fake.clear();

        tx.executeWithoutResult(status -> {
            publisher.publishEvent(new OrderPlacedEvent(orderId));
            status.setRollbackOnly();
        });
        Thread.sleep(1000);
        assertTrue(fake.sent().isEmpty());
    }

    @Test
    void invalidTokensAreDeleted() throws Exception {
        String a = register("a@x.com");
        registerDevice(a, "dead");
        registerDevice(a, "live");
        fake.reportInvalid(List.of("dead"));
        pushService.sendToUser(id("a@x.com"), new Push("ORDER", "t", "b", Map.of(), "orders"));
        assertEquals(List.of("live"), jdbc.queryForList("select token from device_tokens", String.class));
    }

    @Test
    void logsNeverContainTokensOrMessageText(CapturedOutput output) throws Exception {
        String a = register("a@x.com");
        registerDevice(a, "secret-device-token");
        fake.failWith(true);
        pushService.sendToUser(id("a@x.com"), new Push("CHAT", "Secret Title", "Secret Body", Map.of(), "chat"));
        assertTrue(output.getAll().contains("user=" + id("a@x.com")));
        assertTrue(!output.getAll().contains("secret-device-token"));
        assertTrue(!output.getAll().contains("Secret Title"));
        assertTrue(!output.getAll().contains("Secret Body"));
    }

    @Test
    void deviceRegistrationWithoutPlatformKeepsStoredPlatform() throws Exception {
        String a = register("a@x.com");
        registerDevice(a, "t1");
        mvc.perform(post("/api/v1/me/devices").with(auth(a)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"t1\"}"))
                .andExpect(status().isOk());
        assertEquals("android", jdbc.queryForObject("select platform from device_tokens where token='t1'", String.class));
    }

    @Test
    void logoutRemovesDeviceToken() throws Exception {
        String a = register("a@x.com");
        registerDevice(a, "t9");
        mvc.perform(post("/api/v1/auth/logout").with(auth(a)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceToken\":\"t9\"}"))
                .andExpect(status().isOk());
        assertEquals(0, jdbc.queryForObject("select count(*) from device_tokens", Integer.class));
        mvc.perform(post("/api/v1/me/devices").with(auth(a)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"x\"}"))
                .andExpect(status().isUnauthorized());

        String b = register("b@x.com");
        mvc.perform(post("/api/v1/auth/logout").with(auth(b))).andExpect(status().isOk());
    }

    @Test
    void plainLogoutKeepsTheOtherDevicesTokens() throws Exception {
        String phone = register("a@x.com");
        String res = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@x.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String tablet = json.readTree(res).get("data").get("accessToken").asString();
        registerDevice(phone, "a-phone");
        registerDevice(tablet, "a-tablet");

        mvc.perform(post("/api/v1/auth/logout").with(auth(phone))).andExpect(status().isOk());

        assertEquals(List.of("a-phone", "a-tablet"),
                jdbc.queryForList("select token from device_tokens order by token", String.class));
    }

    @Test
    void logoutKeepsTokenOfAnotherUser() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        registerDevice(a, "t9");
        mvc.perform(post("/api/v1/auth/logout").with(auth(b)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceToken\":\"t9\"}"))
                .andExpect(status().isOk());
        assertEquals(1, jdbc.queryForObject("select count(*) from device_tokens", Integer.class));
    }
}
