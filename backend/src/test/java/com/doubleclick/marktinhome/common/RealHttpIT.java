package com.doubleclick.marktinhome.common;

import com.doubleclick.marktinhome.security.TokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

/** Real Tomcat, real filter chain, real error dispatches: things MockMvc cannot see. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RealHttpIT {

    @TempDir
    static Path storageDir;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("app.storage.dir", () -> storageDir.toString());
    }

    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @MockitoSpyBean TokenService tokenService;

    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> send(String method, String path, String token, String contentType, byte[] body)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofByteArray(body));
        if (token != null) b.header("Authorization", "Bearer " + token);
        if (contentType != null) b.header("Content-Type", contentType);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String register() throws Exception {
        String body = "{\"name\":\"T\",\"email\":\"" + UUID.randomUUID() + "@x.com\",\"password\":\"password123\"}";
        HttpResponse<String> r = send("POST", "/api/v1/auth/register", null, "application/json",
                body.getBytes(StandardCharsets.UTF_8));
        assertEquals(200, r.statusCode(), r.body());
        return json.readTree(r.body()).get("data").get("accessToken").asString();
    }

    private void assertEnvelope(HttpResponse<String> r, int status, String message) throws Exception {
        assertEquals(status, r.statusCode(), r.body());
        JsonNode n = json.readTree(r.body());
        assertEquals("error", n.get("status").asString());
        assertTrue(n.get("data").isNull());
        assertEquals(message, n.get("message").asString());
    }

    private static byte[] multipart(String boundary, String contentType, byte[] content) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(content.length + 300);
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"f.bin\"\r\n"
                + "Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(content);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    private HttpResponse<String> upload(String token, String contentType, byte[] content) throws Exception {
        return send("POST", "/api/v1/uploads", token, "multipart/form-data; boundary=xyz",
                multipart("xyz", contentType, content));
    }

    @Test
    void wrongMethodWithValidTokenIs405NotSignedOut() throws Exception {
        String token = register();
        assertEnvelope(send("DELETE", "/api/v1/orders/mine", token, null, null), 405, "This action isn't supported.");
        assertEnvelope(send("GET", "/api/v1/orders/checkout", token, null, null), 405, "This action isn't supported.");
    }

    @Test
    void wrongContentTypeWithValidTokenIs415() throws Exception {
        String token = register();
        assertEnvelope(send("POST", "/api/v1/cart", token, "text/plain", "x".getBytes()), 415,
                "Unsupported content type.");
    }

    @Test
    void unauthenticatedProtectedRouteStill401() throws Exception {
        assertEnvelope(send("GET", "/api/v1/cart", null, null, null), 401, "Please sign in again.");
        assertEnvelope(send("GET", "/api/v1/cart", "garbage", null, null), 401, "Please sign in again.");
    }

    @Test
    void unknownRouteIs404Envelope() throws Exception {
        assertEnvelope(send("GET", "/api/v1/nope", register(), null, null), 404, "Not found.");
    }

    @Test
    void exceptionInsideTokenFilterIs500NotSignedOut() throws Exception {
        doThrow(new IllegalStateException("db down")).when(tokenService).authenticate(eq("boom-token"));
        assertEnvelope(send("GET", "/api/v1/cart", "boom-token", null, null), 500, "Something went wrong.");
    }

    @Test
    void servedUploadHasNosniff() throws Exception {
        String token = register();
        HttpResponse<String> up = upload(token, "image/png", PNG);
        assertEquals(200, up.statusCode(), up.body());
        String url = json.readTree(up.body()).get("data").get("url").asString();
        HttpResponse<String> file = send("GET", url, null, null, null);
        assertEquals(200, file.statusCode());
        assertEquals("nosniff", file.headers().firstValue("X-Content-Type-Options").orElse(null));
    }

    @Test
    void twelveMegabyteVideoUploadsOverRealHttp() throws Exception {
        String token = register();
        HttpResponse<String> r = upload(token, "video/mp4", new byte[12 * 1024 * 1024]);
        assertEquals(200, r.statusCode(), r.body());
    }

    @Test
    void uploadOverRequestLimitIs422Envelope() throws Exception {
        String token = register();
        HttpResponse<String> r = upload(token, "video/mp4", new byte[53 * 1024 * 1024]);
        assertEquals(422, r.statusCode(), r.body());
        JsonNode n = json.readTree(r.body());
        assertEquals("The file is too large.", n.get("message").asString());
        assertEquals("The file is too large.", n.get("data").get("errors").get("file").get(0).asString());
    }
}
