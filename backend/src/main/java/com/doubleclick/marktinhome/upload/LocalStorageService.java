package com.doubleclick.marktinhome.upload;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class LocalStorageService implements StorageService {

    private final Path root;

    public LocalStorageService(@Value("${app.storage.dir}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
    }

    @Override
    public StoredFile store(InputStream in, String extension, String contentType) {
        LocalDate today = LocalDate.now();
        String ext = extension == null ? "" : extension.replaceAll("[^A-Za-z0-9]", "");
        String name = UUID.randomUUID() + (ext.isEmpty() ? "" : "." + ext);
        String key = "%04d/%02d/%s".formatted(today.getYear(), today.getMonthValue(), name);
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new StoredFile(key, "/files/" + key);
    }
}
