package com.doubleclick.marktinhome.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/** Used when no FCM credentials are configured (dev, tests). */
public class LoggingPushSender implements PushSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingPushSender.class);

    @Override
    public List<String> send(List<String> tokens, Push push) {
        log.info("Push (not sent, FCM not configured): {} tokens, category={}, title={}", tokens.size(), push.category(), push.title());
        return List.of();
    }
}
