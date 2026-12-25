package com.doubleclick.marktinhome.notification;

import java.util.List;

public interface PushSender {
    /** Sends to every token and returns the ones the provider reported as no longer valid. */
    List<String> send(List<String> tokens, Push push);
}
