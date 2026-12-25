package com.doubleclick.marktinhome.notification;

import java.util.Map;

/** One notification to deliver. category is "CHAT" or "ORDER"; channelId is the Android channel ("chat" or "orders"). */
public record Push(String category, String title, String body, Map<String, String> data, String channelId) {
}
