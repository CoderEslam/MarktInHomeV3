package com.doubleclick.marktinhome.auth;

import com.doubleclick.marktinhome.support.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIT extends ApiTestBase {

    @MockitoBean
    ResetCodeSender sender;

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private String body(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void registerReturnsTokenAndUser() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"email\":\"A@X.com \",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(7776000))
                .andExpect(jsonPath("$.data.user.email").value("a@x.com"))
                .andExpect(jsonPath("$.data.user.role").value("USER"));
    }

    @Test
    void duplicateEmailIs422() throws Exception {
        register("a@x.com");
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"email\":\"A@x.com\",\"password\":\"password123\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.email[0]").value("This email is already registered."));
    }

    @Test
    void loginWrongPasswordIs401WithMessage() throws Exception {
        register("a@x.com");
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("a@x.com", "wrongpass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message").value("Email or password is incorrect."));
    }

    @Test
    void meNeedsToken() throws Exception {
        mvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    void revokedTokenGets401Envelope() throws Exception {
        register("a@x.com");
        String token = json.readTree(mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("a@x.com", "password123")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .get("data").get("accessToken").asString();
        mvc.perform(post("/api/v1/auth/logout").with(auth(token))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist());
        mvc.perform(get("/api/v1/me").with(auth(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").value("Please sign in again."));
    }

    @Test
    void updateMeChangesProfile() throws Exception {
        String token = register("a@x.com");
        mvc.perform(put("/api/v1/me").with(auth(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New Name\",\"phone\":\"0100\",\"address\":\"Cairo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("New Name"));
        mvc.perform(get("/api/v1/me").with(auth(token)))
                .andExpect(jsonPath("$.data.name").value("New Name"))
                .andExpect(jsonPath("$.data.phone").value("0100"))
                .andExpect(jsonPath("$.data.address").value("Cairo"));
    }

    @Test
    void resetPasswordFlow() throws Exception {
        String oldToken = register("a@x.com");
        mvc.perform(post("/api/v1/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@x.com\"}"))
                .andExpect(status().isOk());
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(sender).send(eq("a@x.com"), code.capture());

        String reset = "{\"email\":\"a@x.com\",\"code\":\"" + code.getValue() + "\",\"password\":\"newpassword1\"}";
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON).content(reset))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/me").with(auth(oldToken))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("a@x.com", "newpassword1")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON).content(reset))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.code[0]").value("The code is invalid or has expired."));
    }

    @Test
    void forgotPasswordForUnknownEmailStill200() throws Exception {
        mvc.perform(post("/api/v1/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@x.com\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void adminEmailGetsAdminRole() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"B\",\"email\":\"Boss@x.com\",\"password\":\"password123\"}"))
                .andExpect(jsonPath("$.data.user.role").value("ADMIN"));
    }

    private String resetBody(String code) {
        return "{\"email\":\"a@x.com\",\"code\":\"" + code + "\",\"password\":\"newpassword1\"}";
    }

    private void forgot() throws Exception {
        mvc.perform(post("/api/v1/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@x.com\"}")).andExpect(status().isOk());
    }

    @Test
    void requestingNewCodeInvalidatesOldOne() throws Exception {
        register("a@x.com");
        forgot();
        forgot();
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(sender, org.mockito.Mockito.times(2)).send(eq("a@x.com"), code.capture());
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody(code.getAllValues().get(0))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.code[0]").value("The code is invalid or has expired."));
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody(code.getAllValues().get(1))))
                .andExpect(status().isOk());
    }

    @Test
    void codeBurnsAfterFiveWrongAttempts() throws Exception {
        register("a@x.com");
        forgot();
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(sender).send(eq("a@x.com"), code.capture());
        String wrong = code.getValue().equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                            .content(resetBody(wrong)))
                    .andExpect(status().isUnprocessableContent());
        }
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody(code.getValue())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.code[0]").value("The code is invalid or has expired."));
    }

    @Test
    void missingCodeIs422() throws Exception {
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@x.com\",\"password\":\"newpassword1\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.code[0]").exists());
    }

    @Test
    void concurrentWrongGuessesStillCapAtFive() throws Exception {
        register("a@x.com");
        forgot();
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(sender).send(eq("a@x.com"), code.capture());
        String wrong = code.getValue().equals("000000") ? "111111" : "000000";
        var pool = java.util.concurrent.Executors.newFixedThreadPool(10);
        try {
            var futures = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 10; i++) {
                futures.add(pool.submit(() -> {
                    mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                            .content(resetBody(wrong)));
                    return null;
                }));
            }
            for (var f : futures) {
                f.get();
            }
        } finally {
            pool.shutdown();
        }
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody(code.getValue())))
                .andExpect(status().isUnprocessableContent());
        Integer attempts = jdbcTemplate.queryForObject("select max(attempts) from password_reset_codes", Integer.class);
        org.junit.jupiter.api.Assertions.assertTrue(attempts >= 5, "attempts was " + attempts);
    }
}
