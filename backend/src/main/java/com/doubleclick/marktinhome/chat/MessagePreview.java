package com.doubleclick.marktinhome.chat;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The one place preview text is worded; used for reply previews and chat push bodies. */
final class MessagePreview {

    static final int TEXT_LIMIT = 100;

    private MessagePreview() {
    }

    static String of(Message m) {
        if (m.isDeleted()) return "This message was deleted";
        String body = m.getBody() == null ? "" : m.getBody();
        return switch (m.getType()) {
            case TEXT -> cut(body, TEXT_LIMIT);
            case IMAGE -> "Photo";
            case VIDEO -> "Video";
            case VOICE -> "Voice message";
            case FILE -> body.isBlank() ? "File" : body;
            case CONTACT -> contactName(body);
            case LOCATION -> "Location";
        };
    }

    /** Cuts by code points so a surrogate pair is never split. */
    private static String cut(String s, int max) {
        if (s.codePointCount(0, s.length()) <= max) return s;
        return s.substring(0, s.offsetByCodePoints(0, max));
    }

    private static String contactName(String body) {
        try {
            JsonNode root = JsonMapper.shared().readTree(body);
            JsonNode name = root == null ? null : root.get("name");
            if (name != null && name.isString() && !name.stringValue().isBlank()) return name.stringValue();
        } catch (JacksonException ignored) {
            // stored contacts are validated JSON; anything else (legacy data) falls through
        }
        return "Contact";
    }
}
