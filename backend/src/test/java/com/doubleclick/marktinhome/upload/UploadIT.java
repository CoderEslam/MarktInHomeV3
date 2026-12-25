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

    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    UploadRepository uploadRepo;

    private long storedFiles() throws Exception {
        try (var s = java.nio.file.Files.walk(storageDir)) {
            return s.filter(java.nio.file.Files::isRegularFile).count();
        }
    }

    @Test
    void largeVideoAccepted() throws Exception {
        String token = register("up4@x.com");
        mvc.perform(multipart("/api/v1/uploads")
                        .file(new MockMultipartFile("file", "a.mp4", "video/mp4", new byte[11 * 1024 * 1024]))
                        .with(auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contentType").value("video/mp4"));
    }

    @Test
    void largeImageRejected() throws Exception {
        String token = register("up5@x.com");
        byte[] big = new byte[11 * 1024 * 1024];
        System.arraycopy(PNG, 0, big, 0, PNG.length);
        mvc.perform(multipart("/api/v1/uploads")
                        .file(new MockMultipartFile("file", "a.png", "image/png", big)).with(auth(token)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.file[0]").value("The file is too large."));
    }

    @Test
    void failedDbSaveRemovesStoredFile() throws Exception {
        String token = register("up6@x.com");
        long before = storedFiles();
        org.mockito.Mockito.doThrow(new IllegalStateException("db down"))
                .when(uploadRepo).save(org.mockito.ArgumentMatchers.any(Upload.class));
        mvc.perform(multipart("/api/v1/uploads")
                        .file(new MockMultipartFile("file", "a.png", "image/png", PNG)).with(auth(token)))
                .andExpect(status().is5xxServerError());
        org.junit.jupiter.api.Assertions.assertEquals(before, storedFiles());
    }
}
