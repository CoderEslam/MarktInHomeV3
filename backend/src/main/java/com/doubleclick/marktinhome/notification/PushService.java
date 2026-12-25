package com.doubleclick.marktinhome.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);

    private final DeviceTokenRepository devices;
    private final PushSender sender;

    public PushService(DeviceTokenRepository devices, PushSender sender) {
        this.devices = devices;
        this.sender = sender;
    }

    /** Best effort: never throws. */
    public void sendToUser(long userId, Push push) {
        try {
            List<String> tokens = devices.findByUserId(userId).stream().map(DeviceToken::getToken).toList();
            if (tokens.isEmpty()) return;
            log.info("Sending push: category={}, user={}, tokens={}", push.category(), userId, tokens.size());
            List<String> invalid = sender.send(tokens, push);
            if (invalid != null && !invalid.isEmpty()) {
                devices.deleteByTokenIn(invalid);
            }
        } catch (Exception e) {
            // The class only: a message may carry tokens or user data.
            log.warn("Push to user {} failed: {}", userId, e.getClass().getSimpleName());
        }
    }
}
