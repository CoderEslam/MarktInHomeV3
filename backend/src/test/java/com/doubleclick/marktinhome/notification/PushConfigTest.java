package com.doubleclick.marktinhome.notification;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PushConfigTest {

    @Test
    void missingCredentialsFileFailsFast(@TempDir Path dir) {
        String path = dir.resolve("no-such-service-account.json").toString();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> new PushConfig().pushSender(path));
        assertEquals("FCM credentials file not found: " + path, e.getMessage());
    }

    @Test
    void directoryIsNotACredentialsFile(@TempDir Path dir) {
        String path = dir.toString();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> new PushConfig().pushSender(path));
        assertEquals("FCM credentials file not found: " + path, e.getMessage());
    }

    @Test
    void blankPathUsesTheLoggingSender() {
        assertInstanceOf(LoggingPushSender.class, new PushConfig().pushSender(" "));
    }
}
