package com.doubleclick.marktinhome.upload;

import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/uploads")
public class UploadController {

    private static final long MB = 1024L * 1024L;
    private static final long IMAGE_MAX = 10 * MB;
    private static final long OTHER_MAX = 50 * MB;
    private static final String NOT_ALLOWED = "This file type isn't allowed.";

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "video/mp4", "mp4",
            "audio/mpeg", "mp3",
            "audio/mp4", "m4a",
            "audio/aac", "aac",
            "application/pdf", "pdf");

    private final StorageService storage;
    private final UploadRepository uploads;

    public UploadController(StorageService storage, UploadRepository uploads) {
        this.storage = storage;
        this.uploads = uploads;
    }

    @PostMapping
    public ApiResponse<UploadDto> upload(@AuthenticationPrincipal CurrentUser me,
                                         @RequestPart("file") MultipartFile file) {
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        String ext = EXTENSIONS.get(type);
        if (ext == null) {
            throw ApiException.unprocessable("file", NOT_ALLOWED);
        }
        boolean image = type.startsWith("image/");
        if (file.getSize() > (image ? IMAGE_MAX : OTHER_MAX)) {
            throw ApiException.unprocessable("file", "The file is too large.");
        }
        if (image && !magicMatches(file, type)) {
            throw ApiException.unprocessable("file", NOT_ALLOWED);
        }
        StoredFile stored;
        try (InputStream in = file.getInputStream()) {
            stored = storage.store(in, ext, type);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Upload saved;
        try {
            saved = uploads.save(new Upload(me.id(), stored.url(), type, file.getSize()));
        } catch (RuntimeException e) {
            storage.delete(stored.key());
            throw e;
        }
        return ApiResponse.ok(UploadDto.from(saved));
    }

    private static boolean magicMatches(MultipartFile file, String type) {
        byte[] h = new byte[12];
        int n;
        try (InputStream in = file.getInputStream()) {
            n = in.readNBytes(h, 0, h.length);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return switch (type) {
            case "image/jpeg" -> n >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
            case "image/png" -> n >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G'
                    && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A;
            case "image/webp" -> n >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                    && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
            default -> false;
        };
    }
}
