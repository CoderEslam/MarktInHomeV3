package com.doubleclick.marktinhome.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Only dev and test have a ResetCodeSender (it logs the code). Any other profile has no way to send the
 * code yet (stage 5: email), so the app refuses to start instead of writing reset codes to its log.
 */
@Configuration
public class ResetCodeSenderConfig {

    @Bean
    @Profile("!dev & !test")
    ResetCodeSender missingResetCodeSender() {
        throw new IllegalStateException("No reset-code sender is configured for this profile.");
    }
}
