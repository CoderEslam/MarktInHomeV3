package com.doubleclick.marktinhome.upload;

import java.io.InputStream;

public interface StorageService {
    /** Stores the stream and returns its key (relative path) and server-relative url. */
    StoredFile store(InputStream in, String extension, String contentType);

    /** Removes a stored file by key; best effort, never throws. */
    void delete(String key);
}
