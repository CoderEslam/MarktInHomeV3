package com.doubleclick.marktinhome.dashboard;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DashboardIT extends ApiTestBase {

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private void order(String seller, String buyer, String status, String total, String at, Double lat, Double lng) {
        jdbc.update("INSERT INTO orders (buyer_id, seller_id, status, recipient_name, phone, address, latitude, longitude, total, created_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?)",
                id(buyer), id(seller), status, "Ann", "0100", "Street 1", lat, lng,
                // created_at holds the UTC wall-clock (DATETIME); bind it as such, not in the JVM's zone.
                new java.math.BigDecimal(total), LocalDateTime.ofInstant(Instant.parse(at), ZoneOffset.UTC));
    }

    @Test
    void onlyMyAcceptedOrdersCount() throws Exception {
        String s = register("s@x.com");
        String b = register("b@x.com");
        register("o@x.com");
        order("s@x.com", "b@x.com", "ACCEPTED", "100", "2026-03-05T10:00:00Z", null, null);
        order("s@x.com", "b@x.com", "ACCEPTED", "50", "2026-03-06T10:00:00Z", null, null);
        order("s@x.com", "b@x.com", "PENDING", "70", "2026-03-06T10:00:00Z", null, null);
        order("s@x.com", "b@x.com", "CANCELLED", "30", "2026-03-06T10:00:00Z", null, null);
        order("o@x.com", "b@x.com", "ACCEPTED", "999", "2026-03-06T10:00:00Z", null, null);
        mvc.perform(get("/api/v1/dashboard?year=2026&month=3").with(auth(s)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSales").value(150.0))
                .andExpect(jsonPath("$.data.totalOrders").value(2));
        mvc.perform(get("/api/v1/dashboard?year=2026&month=3").with(auth(b)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSales").value(0))
                .andExpect(jsonPath("$.data.totalOrders").value(0));
    }

    @Test
    void monthsAndDaysFilled() throws Exception {
        String s = register("s@x.com");
        register("b@x.com");
        order("s@x.com", "b@x.com", "ACCEPTED", "10", "2026-03-05T10:00:00Z", null, null);
        order("s@x.com", "b@x.com", "ACCEPTED", "20", "2026-03-05T12:00:00Z", null, null);
        order("s@x.com", "b@x.com", "ACCEPTED", "5", "2026-07-20T12:00:00Z", null, null);
        mvc.perform(get("/api/v1/dashboard?year=2026&month=3").with(auth(s)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.months.length()").value(12))
                .andExpect(jsonPath("$.data.months[2].month").value(3))
                .andExpect(jsonPath("$.data.months[2].orders").value(2))
                .andExpect(jsonPath("$.data.months[2].sales").value(30.0))
                .andExpect(jsonPath("$.data.months[0].orders").value(0))
                .andExpect(jsonPath("$.data.days.length()").value(31))
                .andExpect(jsonPath("$.data.days[4].day").value(5))
                .andExpect(jsonPath("$.data.days[4].orders").value(2))
                .andExpect(jsonPath("$.data.yearOrders").value(3))
                .andExpect(jsonPath("$.data.yearSales").value(35.0))
                .andExpect(jsonPath("$.data.years", org.hamcrest.Matchers.hasItem(2026)));
    }

    @Test
    void bucketsFollowTimeZone() throws Exception {
        String s = register("s@x.com");
        register("b@x.com");
        order("s@x.com", "b@x.com", "ACCEPTED", "10", "2026-01-31T21:30:00Z", null, null);
        mvc.perform(get("/api/v1/dashboard?year=2026&month=1&tz=Africa/Cairo").with(auth(s)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.months[0].orders").value(1))
                .andExpect(jsonPath("$.data.months[1].orders").value(0))
                .andExpect(jsonPath("$.data.days[30].orders").value(1));
        mvc.perform(get("/api/v1/dashboard?year=2026&month=2&tz=Asia/Tokyo").with(auth(s)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.months[0].orders").value(0))
                .andExpect(jsonPath("$.data.months[1].orders").value(1))
                .andExpect(jsonPath("$.data.days.length()").value(28))
                .andExpect(jsonPath("$.data.days[0].orders").value(1));
        mvc.perform(get("/api/v1/dashboard?tz=Mars/Base").with(auth(s)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.tz").exists());
    }

    @Test
    void locationsOnlyWithCoordinates() throws Exception {
        String s = register("s@x.com");
        register("b@x.com");
        order("s@x.com", "b@x.com", "ACCEPTED", "10", "2026-02-01T10:00:00Z", 30.01, 31.2);
        order("s@x.com", "b@x.com", "ACCEPTED", "10", "2026-03-01T10:00:00Z", null, null);
        order("s@x.com", "b@x.com", "ACCEPTED", "10", "2026-04-01T10:00:00Z", 30.05, 31.3);
        mvc.perform(get("/api/v1/dashboard?year=2026&month=3").with(auth(s)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.locations.length()").value(2))
                .andExpect(jsonPath("$.data.locations[0].latitude").value(30.05))
                .andExpect(jsonPath("$.data.locations[1].latitude").value(30.01))
                .andExpect(jsonPath("$.data.locations[0].address").value("Street 1"))
                .andExpect(jsonPath("$.data.locations[0].recipientName").value("Ann"));
    }

    @Test
    void badMonthAndYearAre422() throws Exception {
        String s = register("s@x.com");
        mvc.perform(get("/api/v1/dashboard?month=13").with(auth(s)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.month").exists());
        mvc.perform(get("/api/v1/dashboard?year=1999").with(auth(s)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.year").exists());
    }

    @Test
    void offsetStyleZonesAreRejected() throws Exception {
        String s = register("s@x.com");
        for (String tz : new String[]{"%2B02:00", "GMT%2B02:00", "UTC%2B2", "Z"}) {
            mvc.perform(get("/api/v1/dashboard?tz=" + tz).with(auth(s)))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.data.errors.tz").exists());
        }
        mvc.perform(get("/api/v1/dashboard?tz=UTC").with(auth(s))).andExpect(status().isOk());
    }

    @Test
    void dashboardNeedsAuth() throws Exception {
        mvc.perform(get("/api/v1/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void defaultsToCurrentYearAndEmptyData() throws Exception {
        String s = register("s@x.com");
        mvc.perform(get("/api/v1/dashboard").with(auth(s)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.year").value(java.time.Year.now(java.time.ZoneOffset.UTC).getValue()))
                .andExpect(jsonPath("$.data.years.length()").value(1))
                .andExpect(jsonPath("$.data.months.length()").value(12));
    }
}
