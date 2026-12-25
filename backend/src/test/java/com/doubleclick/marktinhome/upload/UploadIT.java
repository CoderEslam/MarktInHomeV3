package com.doubleclick.marktinhome.upload;

import com.doubleclick.marktinhome.support.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Path;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UploadIT extends ApiTestBase {

    @TempDir
    static Path storageDir;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("app.storage.dir", () -> storageDir.toString());
    }

    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    @Test
    void uploadPngReturnsUrlThatServesTheFile() throws Exception {
        String token = register("up@x.com");
        String res = mvc.perform(multipart("/api/v1/uploads")
                        .file(new MockMultipartFile("file", "a.png", "image/png", PNG)).with(auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.startsWith("/files/")))
                .andExpect(jsonPath("$.data.contentType").value("image/png"))
                .andExpect(jsonPath("$.data.sizeBytes").value(PNG.length))
                .andReturn().getResponse().getContentAsString();
        String url = json.readTree(res).get("data").get("url").asString();
        byte[] served = mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(PNG, served);
    }

    @Test
    void textFileRejected() throws Exception {
        String token = register("up2@x.com");
        mvc.perform(multipart("/api/v1/uploads")
                        .file(new MockMultipartFile("file", "a.txt", "text/plain", "hello".getBytes())).with(auth(token)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.file[0]").value("This file type isn't allowed."));
    }

    @Test
    void fakePngRejected() throws Exception {
        String token = register("up3@x.com");
        mvc.perform(multipart("/api/v1/uploads")
                        .file(new MockMultipartFile("file", "a.png", "image/png", "hello".getBytes())).with(auth(token)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.file[0]").value("This file type isn't allowed."));
    }

    @Test
    void uploadNeedsAuth() throws Exception {
        mvc.perform(multipart("/api/v1/uploads")
                        .file(new MockMultipartFile("file", "a.png", "image/png", PNG)))
                .andExpect(status().isUnauthorized());
    }
}
