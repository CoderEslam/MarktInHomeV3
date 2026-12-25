package com.doubleclick.marktinhome.notification;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.*;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

public class FcmPushSender implements PushSender {

    private static final String APP_NAME = "marktinhome-push";
    private static final int BATCH = 500;

    private final FirebaseMessaging messaging;

    public FcmPushSender(String credentialsFile) {
        try (InputStream in = new FileInputStream(credentialsFile)) {
            FirebaseOptions options = FirebaseOptions.builder().setCredentials(GoogleCredentials.fromStream(in)).build();
            FirebaseApp app = FirebaseApp.getApps().stream().filter(a -> a.getName().equals(APP_NAME)).findFirst()
                    .orElseGet(() -> FirebaseApp.initializeApp(options, APP_NAME));
            this.messaging = FirebaseMessaging.getInstance(app);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read FCM credentials: " + credentialsFile, e);
        }
    }

    @Override
    public List<String> send(List<String> tokens, Push push) {
        List<String> invalid = new ArrayList<>();
        for (int from = 0; from < tokens.size(); from += BATCH) {
            List<String> chunk = tokens.subList(from, Math.min(tokens.size(), from + BATCH));
            List<Message> messages = chunk.stream().map(t -> message(t, push)).toList();
            try {
                BatchResponse res = messaging.sendEach(messages);
                for (int i = 0; i < res.getResponses().size(); i++) {
                    FirebaseMessagingException ex = res.getResponses().get(i).getException();
                    if (ex != null && (ex.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED
                            || ex.getMessagingErrorCode() == MessagingErrorCode.INVALID_ARGUMENT)) {
                        invalid.add(chunk.get(i));
                    }
                }
            } catch (FirebaseMessagingException e) {
                throw new IllegalStateException("FCM send failed", e);
            }
        }
        return invalid;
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
