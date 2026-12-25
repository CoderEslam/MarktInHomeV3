package com.doubleclick.marktinhome.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
public class PushConfig {

    @Bean
    public PushSender pushSender(@Value("${app.fcm.credentials-file:}") String credentialsFile) {
        if (credentialsFile == null || credentialsFile.isBlank()) {
            return new LoggingPushSender();
        }
        if (!Files.isRegularFile(Path.of(credentialsFile))) {
            throw new IllegalStateException("FCM credentials file not found: " + credentialsFile);
        }
        return new FcmPushSender(credentialsFile);
    }
}
