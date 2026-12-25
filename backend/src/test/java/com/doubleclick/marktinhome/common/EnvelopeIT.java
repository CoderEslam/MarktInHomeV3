package com.doubleclick.marktinhome.common;

import com.doubleclick.marktinhome.support.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EnvelopeIT extends ApiTestBase {

    private String token;

    @org.junit.jupiter.api.BeforeEach
    void signIn() throws Exception {
        token = register("env@x.com");
    }


    @Test
    void okIsEnveloped() throws Exception {
        mvc.perform(get("/api/v1/test/ok").with(auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.a").value(1))
                .andExpect(jsonPath("$.message").value(""))
                .andExpect(jsonPath("$.meta").doesNotExist());
    }

    @Test
    void notFoundIsEnveloped() throws Exception {
        mvc.perform(get("/api/v1/test/missing").with(auth(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message").value("Nothing here"));
    }

    @Test
    void validationIs422WithFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/test/validate").with(auth(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.data.errors.name[0]").exists());
    }

    @Test
    void nonNumericParamIs422() throws Exception {
        mvc.perform(get("/api/v1/test/param").with(auth(token)).param("page", "abc"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.data.errors.page[0]").exists());
    }

    @Test
    void missingRequiredParamIs422() throws Exception {
        mvc.perform(get("/api/v1/test/param").with(auth(token)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.page[0]").exists());
    }

    @Test
    void unexpectedExceptionIs500WithoutLeakingDetail() throws Exception {
        mvc.perform(get("/api/v1/test/boom").with(auth(token)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message").value("Something went wrong."))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret detail"))));
    }

    @Test
    void pageHasSnakeCaseMeta() throws Exception {
        mvc.perform(get("/api/v1/test/page").with(auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0]").value("x"))
                .andExpect(jsonPath("$.meta.current_page").value(1))
                .andExpect(jsonPath("$.meta.per_page").value(20))
                .andExpect(jsonPath("$.meta.total").value(41))
                .andExpect(jsonPath("$.meta.last_page").value(3));
    }

    @Test
    void unknownRouteIs404Envelope() throws Exception {
        mvc.perform(get("/api/v1/does-not-exist").with(auth(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message").value("Not found."));
    }

    @Test
    void testRoutesAreNotPublic() throws Exception {
        mvc.perform(get("/api/v1/test/ok")).andExpect(status().isUnauthorized());
    }
}
