package com.doubleclick.marktinhome.common;

import com.doubleclick.marktinhome.group.PostMediaType;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.group.dto.PostMediaDto;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class MediaRules {

    public static final String MESSAGE = "Upload the file first.";

    private final UploadRepository uploads;

    public MediaRules(UploadRepository uploads) {
        this.uploads = uploads;
    }

    /** Passes for null, for the URL the entity already holds, or for the user's own image/* upload. */
    public void requireOwnImage(String url, long userId, String field, String currentUrl) {
        if (url == null || url.equals(currentUrl)) {
            return;
        }
        Upload up = uploads.findByUrlAndOwnerId(url, userId).orElse(null);
        if (up == null || up.getContentType() == null || !up.getContentType().startsWith("image/")) {
            throw ApiException.unprocessable(field, MESSAGE);
        }
    }

    /**
     * A product's images: 1-10 URLs, each one the product already holds ({@code existing}) or the user's own
     * image/* upload. Failures are a 422 on {@code images}.
     */
    public void requireProductImages(List<String> urls, long userId, java.util.Set<String> existing) {
        if (urls == null || urls.isEmpty() || urls.size() > 10) {
            throw ApiException.unprocessable("images", "Add 1 to 10 photos.");
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String url : urls) {
            if (url == null || url.isBlank()) {
                throw ApiException.unprocessable("images", MESSAGE);
            }
            if (!seen.add(url)) {
                throw ApiException.unprocessable("images", "Each photo can only be added once.");
            }
            requireOwnImage(url, userId, "images", existing.contains(url) ? url : null);
        }
    }

    /**
     * A post's media is 1-10 IMAGE items or exactly one VIDEO item. Each item is either one the post already
     * holds with the same type ({@code existing}, url to type) or the user's own upload of the matching type
     * (image/*, video/mp4).
     */
    public void requirePostMedia(List<PostMediaDto> items, long userId, Map<String, PostMediaType> existing) {
        if (items == null || items.isEmpty()) {
            return;
        }
        List<PostMediaType> types = new ArrayList<>();
        for (PostMediaDto m : items) {
            PostMediaType t = m == null ? null : parse(m.type());
            if (t == null || m.url() == null || m.url().isBlank()) {
                throw ApiException.unprocessable("media", "Each media item needs a url and a type (IMAGE or VIDEO).");
            }
            types.add(t);
        }
        boolean allImages = types.stream().allMatch(t -> t == PostMediaType.IMAGE);
        boolean oneVideo = types.size() == 1 && types.get(0) == PostMediaType.VIDEO;
        if (!(allImages && items.size() <= 10) && !oneVideo) {
            throw ApiException.unprocessable("media", "Add 1 to 10 photos, or a single video.");
        }
        for (int i = 0; i < items.size(); i++) {
            String url = items.get(i).url();
            PostMediaType type = types.get(i);
            if (existing.get(url) == type) {
                continue;
            }
            Upload up = uploads.findByUrlAndOwnerId(url, userId).orElse(null);
            String ct = up == null ? null : up.getContentType();
            boolean ok = ct != null && (type == PostMediaType.IMAGE ? ct.startsWith("image/") : ct.equals("video/mp4"));
            if (!ok) {
                throw ApiException.unprocessable("media", MESSAGE);
            }
        }
    }

    private static PostMediaType parse(String type) {
        try {
            return type == null ? null : PostMediaType.valueOf(type);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
