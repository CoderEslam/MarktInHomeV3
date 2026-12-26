package com.doubleclick.marktinhome.support;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.sql.Statement;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@org.springframework.context.annotation.Import(FakePushSender.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiTestBase {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private FakePushSender fakePush;

    @BeforeEach
    void truncateAllTables() {
        fakePush.clear();
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' "
                        + "AND table_name <> 'flyway_schema_history'",
                String.class);
        // FOREIGN_KEY_CHECKS is per session, so every statement must run on the same connection.
        // TRUNCATE also restarts AUTO_INCREMENT, as RESTART IDENTITY did.
        jdbc.execute((ConnectionCallback<Void>) con -> {
            try (Statement s = con.createStatement()) {
                s.execute("SET FOREIGN_KEY_CHECKS = 0");
                try {
                    for (String t : tables) {
                        s.execute("TRUNCATE TABLE `" + t + "`");
                    }
                } finally {
                    s.execute("SET FOREIGN_KEY_CHECKS = 1");
                }
            }
            return null;
        });
    }

    /** Registers a user (name "Test User", password "password123") and returns the bearer token. */
    protected String register(String email) throws Exception {
        String body = json.writeValueAsString(java.util.Map.of(
                "name", "Test User", "email", email, "password", "password123"));
        String res = mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("data").get("accessToken").asString();
    }

    protected RequestPostProcessor auth(String token) {
        return request -> {
            request.addHeader("Authorization", "Bearer " + token);
            return request;
        };
    }
}
