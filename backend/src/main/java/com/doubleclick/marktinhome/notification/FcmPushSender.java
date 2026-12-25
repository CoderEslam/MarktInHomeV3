package com.doubleclick.marktinhome.notification;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class FcmPushSender implements PushSender {

    private static final Logger log = LoggerFactory.getLogger(FcmPushSender.class);
    private static final String APP_NAME = "marktinhome-push";
    private static final int BATCH = 500;

    /** What one per-token response means: delivered, a token to delete, or a failure to report. */
    enum Outcome { OK, DEAD, LOG }

    private final FirebaseMessaging messaging;

    public FcmPushSender(String credentialsFile) {
        this(messaging(credentialsFile));
    }

    FcmPushSender(FirebaseMessaging messaging) {
        this.messaging = messaging;
    }

    private static FirebaseMessaging messaging(String credentialsFile) {
        try (InputStream in = new FileInputStream(credentialsFile)) {
            FirebaseOptions options = FirebaseOptions.builder().setCredentials(GoogleCredentials.fromStream(in)).build();
            FirebaseApp app = FirebaseApp.getApps().stream().filter(a -> a.getName().equals(APP_NAME)).findFirst()
                    .orElseGet(() -> FirebaseApp.initializeApp(options, APP_NAME));
            return FirebaseMessaging.getInstance(app);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read FCM credentials: " + credentialsFile, e);
        }
    }

    /**
     * Returns the dead tokens. Every per-token failure is counted by error code and reported in one WARN line,
     * which never carries a token or the push text.
     */
    @Override
    public List<String> send(List<String> tokens, Push push) {
        List<String> invalid = new ArrayList<>();
        Map<String, Integer> failures = new TreeMap<>();
        for (int from = 0; from < tokens.size(); from += BATCH) {
            List<String> chunk = tokens.subList(from, Math.min(tokens.size(), from + BATCH));
            List<Message> messages = chunk.stream().map(t -> message(t, push)).toList();
            BatchResponse res;
            try {
                res = messaging.sendEach(messages);
            } catch (FirebaseMessagingException e) {
                MessagingErrorCode code = e.getMessagingErrorCode();
                throw new IllegalStateException(code == null ? "FCM send failed" : "FCM send failed: " + code, e);
            }
            for (int i = 0; i < res.getResponses().size(); i++) {
                FirebaseMessagingException ex = res.getResponses().get(i).getException();
                Outcome outcome = outcome(ex);
                if (outcome == Outcome.OK) continue;
                if (outcome == Outcome.DEAD) invalid.add(chunk.get(i));
                MessagingErrorCode code = ex.getMessagingErrorCode();
                failures.merge(code == null ? "UNKNOWN" : code.name(), 1, Integer::sum);
            }
        }
        if (!failures.isEmpty()) {
            int failed = failures.values().stream().mapToInt(Integer::intValue).sum();
            log.warn("FCM rejected {} of {} {} pushes ({} dead tokens removed): {}",
                    failed, tokens.size(), push.category(), invalid.size(), failures);
        }
        return invalid;
    }

    /** No exception means delivered. */
    static Outcome outcome(FirebaseMessagingException ex) {
        return ex == null ? Outcome.OK : classify(ex.getMessagingErrorCode());
    }

    /**
     * The code of a failed send: DEAD when the token will never work again (it is deleted), LOG for anything else
     * (quota, outage, auth), which is reported and keeps the token. A failure without a code is LOG.
     */
    static Outcome classify(MessagingErrorCode code) {
        if (code == MessagingErrorCode.UNREGISTERED || code == MessagingErrorCode.INVALID_ARGUMENT
                || code == MessagingErrorCode.SENDER_ID_MISMATCH) {
            return Outcome.DEAD;
        }
        return Outcome.LOG;
    }

    @SuppressWarnings("deprecation") // Message.Builder.setToken is the only per-token setter in 9.12
    private static Message message(String token, Push push) {
        return Message.builder()
                .setToken(token)
                .setNotification(Notification.builder().setTitle(push.title()).setBody(push.body()).build())
                .putAllData(push.data())
                .setAndroidConfig(AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .setNotification(AndroidNotification.builder().setChannelId(push.channelId()).build())
                        .build())
                .build();
    }
}
