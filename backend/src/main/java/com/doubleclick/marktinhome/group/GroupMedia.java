package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import org.springframework.stereotype.Component;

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
}
