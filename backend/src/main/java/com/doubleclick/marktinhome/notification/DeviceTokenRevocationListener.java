package com.doubleclick.marktinhome.notification;

import com.doubleclick.marktinhome.security.TokenRevokedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * When every token of a user is revoked (password reset), their phones must stop getting pushes too: a push shows
 * the sender's name and message text in the system tray without the app running. A single-device logout removes
 * only the token the client names, in the logout request itself.
 */
@Component
public class DeviceTokenRevocationListener {

    private static final Logger log = LoggerFactory.getLogger(DeviceTokenRevocationListener.class);

    private final DeviceTokenRepository devices;
    private final TransactionTemplate newTx;

    public DeviceTokenRevocationListener(DeviceTokenRepository devices, PlatformTransactionManager txManager) {
        this.devices = devices;
        this.newTx = new TransactionTemplate(txManager);
        // After commit the finished transaction's resources are still bound; this work needs its own.
        this.newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onTokenRevoked(TokenRevokedEvent event) {
        if (event.tokenHash() != null) return;
        try {
            Integer n = newTx.execute(status -> devices.deleteAllOfUser(event.userId()));
            log.info("All sessions of user {} revoked: {} device tokens deleted", event.userId(), n);
        } catch (Exception e) {
            log.warn("Deleting device tokens of user {} failed: {}", event.userId(), e.getClass().getSimpleName());
        }
    }
}
