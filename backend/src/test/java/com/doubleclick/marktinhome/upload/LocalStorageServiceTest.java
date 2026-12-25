package com.doubleclick.marktinhome.upload;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LocalStorageServiceTest {

    @TempDir
    Path dir;

    private long fileCount() throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(Files::isRegularFile).count();
        }
    }

    @Test
    void failedStreamLeavesNoFile() throws Exception {
        LocalStorageService svc = new LocalStorageService(dir.toString());
        InputStream broken = new InputStream() {
            int n;
            @Override public int read() throws IOException {
                if (n++ < 10) return 1;
                throw new IOException("boom");
            }
        };
        assertThrows(java.io.UncheckedIOException.class, () -> svc.store(broken, "png", "image/png"));
        assertEquals(0, fileCount());
    }

    @Test
    void storeThenDeleteRemovesFile() throws Exception {
        LocalStorageService svc = new LocalStorageService(dir.toString());
        StoredFile f = svc.store(new java.io.ByteArrayInputStream(new byte[]{1, 2}), "png", "image/png");
        assertEquals(1, fileCount());
        svc.delete(f.key());
        assertEquals(0, fileCount());
    }
}
