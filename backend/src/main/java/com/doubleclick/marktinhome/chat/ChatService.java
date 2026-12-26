package com.doubleclick.marktinhome.chat;

import com.doubleclick.marktinhome.chat.dto.*;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.SearchWords;
import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Conversations are always addressed by the other user's id; user_a_id is the lower id of the pair. */
@Service
public class ChatService {

    private static final int MAX_LIMIT = 50;
    private static final int MAX_AFTER = 200;
    private static final String USER_NOT_FOUND = "User not found.";
    private static final String UPLOAD_FIRST = "Upload the file first.";
    private static final Pattern LOCATION =
            Pattern.compile("(-?\\d{1,3}(?:\\.\\d{1,15})?)\\s*,\\s*(-?\\d{1,3}(?:\\.\\d{1,15})?)");

    private final EntityManager em;
    private final ConversationRepository conversations;
    private final ConversationReadRepository reads;
    private final MessageRepository messages;
    private final UserRepository users;
    private final UploadRepository uploads;
    private final ObjectMapper json;
    private final ApplicationEventPublisher events;

    public ChatService(EntityManager em, ConversationRepository conversations, ConversationReadRepository reads,
                       MessageRepository messages, UserRepository users, UploadRepository uploads, ObjectMapper json,
                       ApplicationEventPublisher events) {
        this.em = em;
        this.conversations = conversations;
        this.reads = reads;
        this.messages = messages;
        this.users = users;
        this.uploads = uploads;
        this.json = json;
        this.events = events;
    }

    // ---- users ----

    /** Everyone but the caller, by name; every word of the query (at most 8) must appear in the name or email. */
    @Transactional(readOnly = true)
    public Page<ChatUserDto> users(long me, String query, Pageable pageable) {
        StringBuilder where = new StringBuilder(" from users u where u.id <> :me");
        Map<String, Object> params = new HashMap<>();
        params.put("me", me);
        // LIKE is case-insensitive through the _ci collation; SearchWords escapes %, _ and ! for ESCAPE '!'.
        List<String> words = SearchWords.of(query);
        for (int i = 0; i < words.size(); i++) {
            where.append(" and (u.name like :w").append(i).append(" escape '!' or u.email like :w").append(i)
                    .append(" escape '!')");
            params.put("w" + i, SearchWords.contains(words.get(i)));
        }
        Query count = em.createNativeQuery("select count(*)" + where);
        Query rows = em.createNativeQuery("select u.*" + where + " order by lower(u.name), u.id", User.class);
        params.forEach(count::setParameter);
        params.forEach(rows::setParameter);
        long total = ((Number) count.getSingleResult()).longValue();
        rows.setFirstResult((int) pageable.getOffset());
        rows.setMaxResults(pageable.getPageSize());
        List<?> found = rows.getResultList();
        return new PageImpl<>(found.stream().map(u -> ChatUserDto.of((User) u)).toList(), pageable, total);
    }

    @Transactional(readOnly = true)
    public ChatUserDto user(long id) {
        return ChatUserDto.of(requireUser(id));
    }

    // ---- conversations ----

    /** Queries per page: page (+ count), other users, last messages, unread counts, and reply targets if any. */
    @Transactional(readOnly = true)
    public Page<ConversationDto> conversations(long me, Pageable pageable) {
        Page<Conversation> page = conversations.findActiveFor(me, pageable);
        List<Conversation> list = page.getContent();
        if (list.isEmpty()) return new PageImpl<>(List.of(), pageable, page.getTotalElements());
        List<Long> ids = list.stream().map(Conversation::getId).toList();

        Map<Long, User> others = users.findAllById(list.stream().map(c -> c.otherThan(me)).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, MessageDto> lastByConversation = toDtos(messages.findLastOf(ids)).stream()
                .collect(Collectors.toMap(MessageDto::conversationId, Function.identity()));
        Map<Long, Integer> unread = new HashMap<>();
        for (Object[] row : messages.countUnread(ids, me)) {
            unread.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
        }

        List<ConversationDto> dtos = list.stream().map(c -> {
            User other = others.get(c.otherThan(me));
            return new ConversationDto(c.getId(), other == null ? null : ChatUserDto.of(other),
                    lastByConversation.get(c.getId()), unread.getOrDefault(c.getId(), 0),
                    Timestamps.format(c.getLastMessageAt()));
        }).toList();
        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public UnreadDto unread(long me) {
        return new UnreadDto((int) conversations.countUnread(me));
    }

    // ---- messages ----

    @Transactional(readOnly = true)
    public MessagePageDto history(long me, long otherId, Long before, Long after, int limit) {
        if (before != null && after != null) {
            throw ApiException.unprocessable("after", "Send either before or after, not both.");
        }
        requireUser(otherId);
        Conversation conv = find(me, otherId).orElse(null);
        if (conv == null) return new MessagePageDto(List.of(), false, null);

        List<Message> rows;
        boolean hasMore;
        if (after != null) {
            rows = messages.findByConversationIdAndIdGreaterThanOrderByIdAsc(conv.getId(), after,
                    PageRequest.of(0, MAX_AFTER + 1));
            hasMore = rows.size() > MAX_AFTER;
            rows = rows.subList(0, Math.min(rows.size(), MAX_AFTER));
        } else {
            int size = Math.min(Math.max(limit, 1), MAX_LIMIT);
            PageRequest newest = PageRequest.of(0, size + 1);
            rows = before == null
                    ? messages.findByConversationIdOrderByIdDesc(conv.getId(), newest)
                    : messages.findByConversationIdAndIdLessThanOrderByIdDesc(conv.getId(), before, newest);
            hasMore = rows.size() > size;
            rows = new ArrayList<>(rows.subList(0, Math.min(rows.size(), size)));
            Collections.reverse(rows);
        }
        Long otherRead = reads.findById(new ConversationRead.Key(conv.getId(), otherId))
                .map(ConversationRead::getLastReadMessageId).orElse(null);
        return new MessagePageDto(toDtos(rows), hasMore, otherRead);
    }

    @Transactional
    public MessageDto send(long me, long otherId, SendMessageRequest req) {
        if (otherId == me) {
            throw ApiException.unprocessable("userId", "You can't message yourself.");
        }
        requireUser(otherId);
        String clientId = req.clientId() == null || req.clientId().isBlank() ? null : req.clientId();
        if (clientId != null) {
            Optional<Message> existing = messages.findBySenderIdAndClientId(me, clientId);
            if (existing.isPresent()) return toDto(existing.get());
        }
        Content content = validate(me, req);
        if (req.replyToId() != null) {
            requireReplyTarget(req.replyToId(), me, otherId);
        }

        long userA = Math.min(me, otherId);
        long userB = Math.max(me, otherId);
        long conversationId = conversations.insertIfAbsent(userA, userB);
        Instant now = Timestamps.now();
        Optional<Long> inserted = messages.insertUnlessDuplicate(conversationId, me, req.type().name(),
                content.body(), content.mediaUrl(), req.replyToId(), clientId, now);
        if (inserted.isEmpty()) {
            // A concurrent send with the same client id committed first: answer with that message, publish nothing.
            // Its row is newer than this transaction's snapshot, so only a locking read sees it.
            return toDto(messages.findCommittedBySenderIdAndClientId(me, clientId).orElseThrow());
        }
        long id = inserted.get();
        conversations.touch(conversationId, now);
        events.publishEvent(new MessageSentEvent(id));
        // Replying reads everything before it: the other side's ticks update as with read().
        if (reads.advance(conversationId, me, id) > 0) {
            events.publishEvent(new ConversationReadEvent(conversationId, me, id));
        }
        return toDto(messages.findById(id).orElseThrow());
    }

    @Transactional
    public void read(long me, long otherId, long lastMessageId) {
        requireUser(otherId);
        Conversation conv = find(me, otherId).orElse(null);
        Message m = messages.findById(lastMessageId).orElse(null);
        if (conv == null || m == null || !m.getConversationId().equals(conv.getId())) {
            throw ApiException.unprocessable("lastMessageId", "This message isn't in this conversation.");
        }
        if (reads.advance(conv.getId(), me, lastMessageId) > 0) {
            events.publishEvent(new ConversationReadEvent(conv.getId(), me, lastMessageId));
        }
    }

    @Transactional
    public void delete(long me, long messageId) {
        Message m = messages.findById(messageId).orElse(null);
        if (m == null || m.getSenderId() != me) {
            throw ApiException.notFound("Message not found.");
        }
        if (messages.markDeleted(messageId, Timestamps.now()) > 0) {
            events.publishEvent(new MessageDeletedEvent(messageId));
        }
    }

    // ---- live delivery (after commit) ----

    /** The two participants of a conversation, who every live frame about it goes to. */
    public record Participants(long conversationId, long userAId, long userBId) {
    }

    /** A message as it is now (a deleted one has no body or media), and who a live frame about it goes to. */
    public record Delivery(Participants to, MessageDto message) {
    }

    /** For the after-commit frame listener, which runs on its own thread: reads what was committed. */
    @Transactional(readOnly = true)
    public Optional<Delivery> delivery(long messageId) {
        return messages.findById(messageId).flatMap(m -> conversations.findById(m.getConversationId())
                .map(c -> new Delivery(new Participants(c.getId(), c.getUserAId(), c.getUserBId()), toDto(m))));
    }

    @Transactional(readOnly = true)
    public Optional<Participants> participants(long conversationId) {
        return conversations.findById(conversationId)
                .map(c -> new Participants(c.getId(), c.getUserAId(), c.getUserBId()));
    }

    /** Participants of the conversation a message belongs to, without loading or mapping the message. */
    @Transactional(readOnly = true)
    public Optional<Participants> participantsOfMessage(long messageId) {
        return messages.findConversationId(messageId).flatMap(this::participants);
    }

    // ---- helpers ----

    private User requireUser(long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound(USER_NOT_FOUND));
    }

    private Optional<Conversation> find(long me, long otherId) {
        return conversations.findByUserAIdAndUserBId(Math.min(me, otherId), Math.max(me, otherId));
    }

    private void requireReplyTarget(long replyToId, long me, long otherId) {
        Conversation conv = messages.findById(replyToId)
                .flatMap(target -> conversations.findById(target.getConversationId())).orElse(null);
        if (conv == null || !conv.isBetween(me, otherId)) {
            throw ApiException.unprocessable("replyToId", "You can only reply to a message in this conversation.");
        }
    }

    private record Content(String body, String mediaUrl) {
    }

    private Content validate(long me, SendMessageRequest req) {
        String body = req.body();
        return switch (req.type()) {
            case TEXT -> {
                if (body == null || body.isBlank()) throw ApiException.unprocessable("body", "Write a message.");
                yield new Content(body, null);
            }
            case IMAGE, VIDEO, VOICE -> new Content(null, ownMedia(me, req.type(), req.mediaUrl()));
            case FILE -> {
                String url = ownMedia(me, req.type(), req.mediaUrl());
                String name = body == null ? "" : body.trim();
                if (name.isEmpty() || name.length() > 255) {
                    throw ApiException.unprocessable("body", "The file name must be 1 to 255 characters.");
                }
                yield new Content(name, url);
            }
            case CONTACT -> new Content(contact(body), null);
            case LOCATION -> new Content(location(body), null);
        };
    }

    /** The URL must be one of the caller's own uploads, with a content type that fits the message type. */
    private String ownMedia(long me, MessageType type, String url) {
        if (url == null || url.isBlank()) {
            throw ApiException.unprocessable("mediaUrl", "This field is required.");
        }
        Upload upload = url.startsWith("/files/") ? uploads.findByUrlAndOwnerId(url, me).orElse(null) : null;
        String ct = upload == null || upload.getContentType() == null ? ""
                : upload.getContentType().toLowerCase(Locale.ROOT);
        boolean fits = switch (type) {
            case IMAGE -> ct.startsWith("image/");
            case VIDEO -> ct.equals("video/mp4");
            case VOICE -> ct.startsWith("audio/");
            case FILE -> ct.equals("application/pdf");
            default -> false;
        };
        if (!fits) throw ApiException.unprocessable("mediaUrl", UPLOAD_FIRST);
        return url;
    }

    /** Validates {"name","phone"} with the app's mapper and stores a canonical copy without extra fields. */
    private String contact(String body) {
        String invalid = "Send a contact as {\"name\":\"..\",\"phone\":\"..\"}: name up to 100 and phone up to 30 characters.";
        JsonNode node;
        try {
            node = body == null ? null : json.readTree(body);
        } catch (JacksonException e) {
            throw ApiException.unprocessable("body", invalid);
        }
        String name = node != null && node.isObject() ? stringField(node, "name") : null;
        String phone = node != null && node.isObject() ? stringField(node, "phone") : null;
        if (name == null || name.isEmpty() || name.length() > 100
                || phone == null || phone.isEmpty() || phone.length() > 30) {
            throw ApiException.unprocessable("body", invalid);
        }
        Map<String, String> canonical = new LinkedHashMap<>();
        canonical.put("name", name);
        canonical.put("phone", phone);
        return json.writeValueAsString(canonical);
    }

    private static String stringField(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v != null && v.isString() ? v.stringValue().trim() : null;
    }

    private static String location(String body) {
        String invalid = "Send a location as \"latitude,longitude\" (-90..90, -180..180).";
        Matcher m = LOCATION.matcher(body == null ? "" : body.trim());
        if (!m.matches()) throw ApiException.unprocessable("body", invalid);
        double lat = Double.parseDouble(m.group(1));
        double lng = Double.parseDouble(m.group(2));
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) throw ApiException.unprocessable("body", invalid);
        return body.trim();
    }

    private MessageDto toDto(Message m) {
        return toDtos(List.of(m)).get(0);
    }

    /** One IN query for all reply targets; nothing runs per message. */
    private List<MessageDto> toDtos(List<Message> list) {
        List<Long> replyIds = list.stream().map(Message::getReplyToId).filter(Objects::nonNull).distinct().toList();
        Map<Long, Message> targets = replyIds.isEmpty() ? Map.of() : messages.findAllById(replyIds).stream()
                .collect(Collectors.toMap(Message::getId, Function.identity()));
        return list.stream().map(m -> {
            Message t = m.getReplyToId() == null ? null : targets.get(m.getReplyToId());
            ReplyDto reply = t == null ? null
                    : new ReplyDto(t.getId(), t.getSenderId(), t.getType().name(), MessagePreview.of(t), t.isDeleted());
            boolean deleted = m.isDeleted();
            return new MessageDto(m.getId(), m.getConversationId(), m.getSenderId(), m.getType().name(),
                    deleted ? null : m.getBody(), deleted ? null : m.getMediaUrl(), reply, deleted,
                    Timestamps.format(m.getCreatedAt()), m.getClientId());
        }).toList();
    }
}
