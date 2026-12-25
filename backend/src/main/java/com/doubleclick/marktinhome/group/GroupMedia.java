package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.group.dto.PostMediaDto;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class GroupMedia {

    public static final String MESSAGE = "Upload the file first.";

    private final UploadRepository uploads;

    public GroupMedia(UploadRepository uploads) {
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
     * A post's media is 1-10 IMAGE items or exactly one VIDEO item. Each URL is either one the post already
     * holds ({@code existing}) or the user's own upload of the matching type (image/*, video/mp4).
     */
    public void requirePostMedia(List<PostMediaDto> items, long userId, Set<String> existing) {
        if (items == null || items.isEmpty()) {
            return;
        }
        boolean allImages = true;
        boolean oneVideo = items.size() == 1;
        for (PostMediaDto m : items) {
            if (m == null || m.url() == null || m.url().isBlank() || m.type() == null) {
                throw ApiException.unprocessable("media", "Each media item needs a url and a type.");
            }
            allImages &= m.type() == PostMediaType.IMAGE;
            oneVideo &= m.type() == PostMediaType.VIDEO;
        }
        if (allImages ? items.size() > 10 : !oneVideo) {
            throw ApiException.unprocessable("media", "Add 1 to 10 photos, or a single video.");
        }
        for (PostMediaDto m : items) {
            if (existing.contains(m.url())) {
                continue;
            }
            Upload up = uploads.findByUrlAndOwnerId(m.url(), userId).orElse(null);
            String ct = up == null ? null : up.getContentType();
            boolean ok = ct != null && (m.type() == PostMediaType.IMAGE ? ct.startsWith("image/") : ct.equals("video/mp4"));
            if (!ok) {
                throw ApiException.unprocessable("media", MESSAGE);
            }
        }
    }
}
