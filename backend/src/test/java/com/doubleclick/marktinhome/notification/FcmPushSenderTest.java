package com.doubleclick.marktinhome.notification;

import com.doubleclick.marktinhome.notification.FcmPushSender.Outcome;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.SendResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Per-token classification and failure reporting; FirebaseMessaging is mocked, no FirebaseApp. */
@ExtendWith(OutputCaptureExtension.class)
class FcmPushSenderTest {

    private static final Push PUSH = new Push("CHAT", "Secret Title", "Secret Body", Map.of(), "chat");

    @Test
    void classifiesErrorCodes() {
        assertEquals(Outcome.DEAD, FcmPushSender.classify(MessagingErrorCode.UNREGISTERED));
        assertEquals(Outcome.DEAD, FcmPushSender.classify(MessagingErrorCode.INVALID_ARGUMENT));
        assertEquals(Outcome.DEAD, FcmPushSender.classify(MessagingErrorCode.SENDER_ID_MISMATCH));
        assertEquals(Outcome.LOG, FcmPushSender.classify(MessagingErrorCode.THIRD_PARTY_AUTH_ERROR));
        assertEquals(Outcome.LOG, FcmPushSender.classify(MessagingErrorCode.QUOTA_EXCEEDED));
        assertEquals(Outcome.LOG, FcmPushSender.classify(MessagingErrorCode.UNAVAILABLE));
        assertEquals(Outcome.LOG, FcmPushSender.classify(MessagingErrorCode.INTERNAL));
        assertEquals(Outcome.LOG, FcmPushSender.classify(null)); // failed without a messaging code
        assertEquals(Outcome.OK, FcmPushSender.outcome(null)); // no exception: delivered
    }

    @Test
    void deadTokensAreReturnedAndOtherFailuresAreCountedWithoutTokensOrText(CapturedOutput output) throws Exception {
        FirebaseMessaging messaging = mock(FirebaseMessaging.class);
        List<MessagingErrorCode> codes = new ArrayList<>();
        codes.add(null); // delivered
        codes.add(MessagingErrorCode.UNREGISTERED);
        codes.add(MessagingErrorCode.SENDER_ID_MISMATCH);
        codes.add(MessagingErrorCode.QUOTA_EXCEEDED);
        codes.add(MessagingErrorCode.QUOTA_EXCEEDED);
        codes.add(MessagingErrorCode.UNAVAILABLE);
        BatchResponse batch = batch(codes);
        when(messaging.sendEach(anyList())).thenReturn(batch);
        List<String> tokens = List.of("tok-ok", "tok-gone", "tok-mismatch", "tok-quota1", "tok-quota2", "tok-down");

        List<String> dead = new FcmPushSender(messaging).send(tokens, PUSH);

        assertEquals(List.of("tok-gone", "tok-mismatch"), dead);
        String log = output.getAll();
        assertTrue(log.contains("WARN"), log);
        assertTrue(log.contains("QUOTA_EXCEEDED=2"), log);
        assertTrue(log.contains("UNAVAILABLE=1"), log);
        assertTrue(log.contains("UNREGISTERED=1"), log);
        assertTrue(log.contains("SENDER_ID_MISMATCH=1"), log);
        assertFalse(log.contains("tok-"), log);
        assertFalse(log.contains("Secret"), log);
    }

    @Test
    void allDeliveredLogsNoWarning(CapturedOutput output) throws Exception {
        FirebaseMessaging messaging = mock(FirebaseMessaging.class);
        List<MessagingErrorCode> codes = new ArrayList<>();
        codes.add(null);
        BatchResponse batch = batch(codes);
        when(messaging.sendEach(anyList())).thenReturn(batch);

        assertEquals(List.of(), new FcmPushSender(messaging).send(List.of("tok-ok"), PUSH));
        assertFalse(output.getAll().contains("FCM"), output.getAll());
    }

    @Test
    void batchFailureKeepsItsErrorCode() throws Exception {
        FirebaseMessaging messaging = mock(FirebaseMessaging.class);
        FirebaseMessagingException down = mock(FirebaseMessagingException.class);
        when(down.getMessagingErrorCode()).thenReturn(MessagingErrorCode.QUOTA_EXCEEDED);
        when(messaging.sendEach(anyList())).thenThrow(down);

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> new FcmPushSender(messaging).send(List.of("tok-1"), PUSH));

        assertTrue(e.getMessage().contains("QUOTA_EXCEEDED"), e.getMessage());
        assertFalse(e.getMessage().contains("tok-"), e.getMessage());
        assertSame(down, e.getCause());
    }

    /** One response per code; null means delivered. */
    private static BatchResponse batch(List<MessagingErrorCode> codes) {
        List<SendResponse> responses = new ArrayList<>();
        for (MessagingErrorCode code : codes) {
            SendResponse r = mock(SendResponse.class);
            if (code != null) {
                FirebaseMessagingException ex = mock(FirebaseMessagingException.class);
                when(ex.getMessagingErrorCode()).thenReturn(code);
                when(r.getException()).thenReturn(ex);
                when(r.isSuccessful()).thenReturn(false);
            } else {
                when(r.isSuccessful()).thenReturn(true);
            }
            responses.add(r);
        }
        BatchResponse batch = mock(BatchResponse.class);
        when(batch.getResponses()).thenReturn(responses);
        when(batch.getSuccessCount()).thenReturn((int) codes.stream().filter(c -> c == null).count());
        when(batch.getFailureCount()).thenReturn((int) codes.stream().filter(c -> c != null).count());
        return batch;
    }
}
