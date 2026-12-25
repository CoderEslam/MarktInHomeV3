package com.doubleclick.marktinhome.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Dev and test only: the code goes to the log. */
@Component
@Profile({"dev", "test"})
public class LoggingResetCodeSender implements ResetCodeSender {
    private static final Logger log = LoggerFactory.getLogger(LoggingResetCodeSender.class);

    @Override
    public void send(String email, String code) {
        // stage 5: send email
        log.info("Password reset code for {}: {}", email, code);
    }
}
