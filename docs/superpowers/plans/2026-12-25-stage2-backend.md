# Stage 2 Backend (chat + stories + push) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add one-to-one chat (REST + a live WebSocket), stories, device registration and push notifications (chat messages, new orders, order decisions) to the stage 1 backend in `backend/`.

**Architecture:** New feature packages `notification`, `chat` and `story` follow the stage 1 layout (entity, repository, service, controller, `dto/` records). Writes happen over REST only. After a transaction commits, Spring application events fan out to two places: the WebSocket registry, which pushes live frames to open sockets, and the push service, which sends FCM, or only logs it when no Firebase service account is configured. The WebSocket at `/ws` is plain JSON frames and authenticates with the bearer token in `Sec-WebSocket-Protocol`.

**Tech Stack:** as stage 1, plus:
- `spring-boot-starter-websocket` (Boot-managed);
- `com.google.firebase:firebase-admin:9.12.0`;
- test-only `org.awaitility:awaitility` (Boot-managed).

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md`, sections 6.1, 6.4, 7.3 and 7.5. The stage 1 contract is `docs/superpowers/plans/2026-12-25-stage1-backend.md`, and stage 1 rulings are in `docs/superpowers/stage1-followups.md`. The app plan `docs/superpowers/plans/2026-12-25-stage2-compose-app.md` consumes the contract defined here.

## Global Constraints

- **Stage 1 rules still bind:**
  - the response envelope; every success is HTTP 200;
  - 401/403/404/409/422 errors, and a 422 carries `data.errors`;
  - paged lists carry snake_case `meta`;
  - camelCase DTO records;
  - timestamps through `common/Timestamps` (`yyyy-MM-dd'T'HH:mm:ss.SSS'Z'`);
  - Java 17, no Lombok, package root `com.doubleclick.marktinhome`.
- **Schema changes** go in new migrations (`V3__...`); never edit V1 or V2.
- **No secrets in the repo.** The FCM service-account path comes from `app.fcm.credentials-file` (env `APP_FCM_CREDENTIALS_FILE`). When it is blank, a logging push sender is used: it logs the category, the recipient user id and the token count, never tokens or message text.
- **Pushes and socket frames go out only after the transaction commits.** A push or socket failure never fails or rolls back the request that caused it.
- **Write path:** one-to-one only, and conversations are addressed by the **other user's id** in every URL. Messages are sent over REST only; the socket carries server → client events plus the `typing` and `read` frames from the client.
- **Media checks:** a message's or story's media URL must be a `/files/...` URL from the caller's own row in `uploads`, and its `content_type` must match the message type:
  - `IMAGE` → `image/*`;
  - `VIDEO` → `video/mp4`;
  - `VOICE` → `audio/*`;
  - `FILE` → `application/pdf`.
- **Preview text** is used in pushes and in the app list. Wording:
  - `TEXT` → the text cut to 100 characters;
  - `IMAGE` → "Photo";
  - `VIDEO` → "Video";
  - `VOICE` → "Voice message";
  - `FILE` → the file name;
  - `CONTACT` → the contact name;
  - `LOCATION` → "Location";
  - deleted → "This message was deleted".
- `backend/` is its own build. Never touch `app/` or `compose-app/` in this plan.

## Review Focus

1. **A send retried after a timeout** (same `clientId`) stores one message and returns the same one, never a duplicate. Test: Task 2 `resendingSameClientIdReturnsSameMessage`.
2. **A rolled-back transaction never pushes, and a failing push never breaks the request.** Tests: Task 1 `listenerIgnoresRolledBackTransaction`, `pushFailureDoesNotFailAccept`.
3. **Logging out on a device closes that device's socket**, and the revoked token cannot reconnect. Test: Task 3 `logoutClosesSocketAndBlocksReconnect`.
4. **Another person's things can't be used:** an upload the caller doesn't own, or a reply target from a different conversation, is refused with 422, never stored. Tests: Task 2 `foreignMediaUrlIs422`, `replyFromOtherConversationIs422`.
5. **An expired story never shows**, even before the cleanup job has run. Test: Task 4 `expiredStoryHidden`.

---

## File structure

```
backend/src/main/java/com/doubleclick/marktinhome/
├── notification/  DeviceToken(+Repository), DeviceController (POST /me/devices), Push, PushSender,
│                  LoggingPushSender, FcmPushSender, PushConfig, PushService, PushExecutorConfig
├── order/         + OrderPlacedEvent, OrderDecidedEvent, OrderPushListener (OrderEvents + NoOpOrderEvents deleted)
├── chat/          Conversation, ConversationRead, Message(+Repositories), MessageType, ChatService, ChatController,
│                  ChatUserController (GET /users, /users/{id}), MessageSentEvent, MessageDeletedEvent,
│                  ConversationReadEvent, dto/*
├── chat/ws/       WebSocketConfig, TokenHandshakeInterceptor, ChatSocketHandler, ChatSocketRegistry,
│                  ChatFrameListener (events → frames), PresenceService
└── story/         Story(+Repository), StoryService, StoryController, StoryCleanup, dto/*
backend/src/main/resources/db/migration/V3__chat_client_id.sql
backend/src/test/java/.../{notification/PushIT, chat/ChatIT, chat/ChatSocketIT, story/StoryIT}.java
backend/src/test/java/.../support/FakePushSender.java
```

---

### Task 1: Device tokens, push service, and order pushes after commit

**Files:**
- Create: `notification/{DeviceToken,DeviceTokenRepository,DeviceController,Push,PushSender,LoggingPushSender,FcmPushSender,PushConfig,PushService,PushExecutorConfig}.java`, `notification/dto/DeviceRequest.java`, `auth/dto/LogoutRequest.java`.
- Create: `order/{OrderPlacedEvent,OrderDecidedEvent,OrderPushListener}.java`.
- Delete: `order/OrderEvents.java`, `order/NoOpOrderEvents.java`.
- Modify:
  - `order/OrderService.java`: publish events instead of calling `OrderEvents`;
  - `auth/AuthController.java`: logout takes an optional body;
  - `build.gradle.kts`: firebase-admin and awaitility;
  - `application.yml`: `app.fcm.credentials-file: ${APP_FCM_CREDENTIALS_FILE:}`.
- Test: `notification/PushIT.java`, `support/FakePushSender.java`.

**Interfaces:**
- Produces:
  - `record Push(String category /* "CHAT" | "ORDER" */, String title, String body, Map<String,String> data, String channelId /* "chat" | "orders" */)`.
  - `interface PushSender { List<String> send(List<String> tokens, Push push); }`. It returns the tokens FCM reported as no longer valid (`UNREGISTERED`, or `INVALID_ARGUMENT` for that token).
  - `LoggingPushSender` always returns an empty list.
  - `FcmPushSender`:
    - initializes a named `FirebaseApp` from the credentials file;
    - sends with `FirebaseMessaging.sendEach`;
    - each message has `notification(title, body)`, all `data`, and `AndroidConfig` with `priority HIGH` and `AndroidNotification.channelId(channelId)`.
  - `PushConfig` picks the sender: `FcmPushSender` when `app.fcm.credentials-file` is non-blank, otherwise `LoggingPushSender`. A non-blank path that doesn't exist fails startup with "FCM credentials file not found: <path>".
  - `PushService.sendToUser(long userId, Push push)`:
    - loads that user's device tokens;
    - does nothing when there are none;
    - calls the sender;
    - deletes the returned invalid tokens;
    - catches and logs any exception, so it never throws.
  - `PushExecutorConfig` defines a `ThreadPoolTaskExecutor` bean named `pushExecutor` (core 2, max 4, queue 500, thread prefix `push-`). Async listeners run on it, via `@EnableAsync` and `@Async("pushExecutor")`.
- Endpoints:
  - `POST me/devices`, body `DeviceRequest(@NotBlank @Size(max=512) String token, @Size(max=32) String platform)`, returns `data: null`.
    - Upsert by token. A token already stored for another user moves to the caller, because the device switched accounts.
    - Sets `updated_at = now()`.
  - `POST auth/logout` takes an optional body `LogoutRequest(String deviceToken)`.
    - When present, it also deletes that device-token row, but only if it belongs to the caller.
    - It still revokes the access token as before. A missing body keeps working.
- Order events:
  - `OrderService` publishes `OrderPlacedEvent(long orderId)` for each order created at checkout, and `OrderDecidedEvent(long orderId)` on accept or cancel, through `ApplicationEventPublisher`.
  - `OrderPushListener` handles them with `@TransactionalEventListener(phase = AFTER_COMMIT)` plus `@Async("pushExecutor")`. It reloads the order with buyer, seller and total, then sends:
    - **Order placed**, to the seller:
      - title "New order";
      - body "{buyerName} placed an order of {total}", where `total` is plain with 2 decimals;
      - data `{category: "ORDER", action: "new_order", order_id: "<id>", status: "PENDING"}`;
      - channel `orders`.
    - **Order decided**, to the buyer:
      - title "Order accepted" or "Order cancelled";
      - body "Your order #{id} was accepted by {sellerName}." or "... was cancelled by {sellerName}.";
      - data `{category: "ORDER", action: "order_status", order_id, status}`.
- Test support: `FakePushSender`, a `@TestConfiguration` with `@Primary` bean, records `(tokens, push)` pairs in a thread-safe list, and can be told to throw. `ApiTestBase` clears it before each test.

- [ ] **Step 1: Write failing tests in `PushIT`** (extends `ApiTestBase`, imports `FakePushSender`; wait for async sends with Awaitility, up to 5 s):
  - `deviceRegistrationUpsertsAndMovesBetweenUsers`:
    - user A registers token `t1`, and registering it again leaves one row;
    - user B then registers `t1`, and the row now belongs to B.
  - `sellerGetsPushWhenOrderPlaced`:
    - the seller registers `s-tok`, and the buyer checks out one item from that seller;
    - the fake receives tokens `["s-tok"]`, with `push.data.action == "new_order"`, `push.data.order_id` equal to the order id, `push.channelId == "orders"`, and `push.title == "New order"`.
  - `buyerGetsPushWhenOrderAccepted`:
    - the buyer registers `b-tok`, and the seller accepts;
    - the fake receives `["b-tok"]` with `data.status == "ACCEPTED"` and title "Order accepted".
  - `pushFailureDoesNotFailAccept` (Review Focus 2): the fake throws, and accept still returns 200 with `status == "ACCEPTED"`.
  - `listenerIgnoresRolledBackTransaction` (Review Focus 2):
    - inside a `TransactionTemplate`, publish `OrderPlacedEvent(orderId)` for a real order, then call `setRollbackOnly()`;
    - after 1 s the fake has recorded nothing.
  - `invalidTokensAreDeleted`:
    - the fake returns `["dead"]` for a user with tokens `dead` and `live`;
    - after a push, only `live` remains.
  - `logoutRemovesDeviceToken`:
    - register `t9`, then `POST auth/logout` with `{"deviceToken":"t9"}`;
    - the row is gone and the token gets 401;
    - a logout with no body still returns 200.
- [ ] **Step 2: Run** `cd backend && ./gradlew test --tests '*PushIT'`. Expected: FAIL (classes missing).
- [ ] **Step 3: Implement** everything in the Interfaces block. `me/devices` needs no SecurityConfig change; it is authenticated by default.
- [ ] **Step 4: Run** `./gradlew test`. Expected: every test passes, including stage 1's `OrderIT` after `OrderEvents` was removed.
- [ ] **Step 5: Commit** `git commit -m "backend: device tokens, push service, order pushes after commit"`

---

### Task 2: Conversations and messages (REST)

**Files:**
- Create:
  - `chat/{Conversation,ConversationRead,Message,MessageType}.java` and their repositories;
  - `chat/{ChatService,ChatController,ChatUserController,MessageSentEvent,MessageDeletedEvent,ConversationReadEvent}.java`;
  - `chat/dto/{ChatUserDto,ConversationDto,MessageDto,ReplyDto,MessagePageDto,SendMessageRequest,ReadRequest,UnreadDto}.java`;
  - `db/migration/V3__chat_client_id.sql`.
- Modify: `upload/UploadRepository.java`, adding `Optional<Upload> findByUrlAndOwnerId(String url, long ownerId)` (adapt to the entity's field names).
- Test: `chat/ChatIT.java`.

**Interfaces:**
- **Migration V3:**
  - `ALTER TABLE messages ADD COLUMN client_id VARCHAR(64)`;
  - a unique index on `(sender_id, client_id)` where `client_id IS NOT NULL`;
  - an index on `conversations(user_a_id, last_message_at DESC)` and one on `conversations(user_b_id, last_message_at DESC)`.
- **DTOs:**
  - `ChatUserDto(long id, String name, String imageUrl, boolean online, String lastSeenAt)`. `online` is `users.status == ONLINE`.
  - `ReplyDto(long id, long senderId, String type, String preview, boolean deleted)`.
  - `MessageDto(long id, long conversationId, long senderId, String type, String body, String mediaUrl, ReplyDto replyTo, boolean deleted, String createdAt, String clientId)`. A deleted message has `body = null` and `mediaUrl = null`, and keeps its `type`.
  - `ConversationDto(long id, ChatUserDto otherUser, MessageDto lastMessage, int unreadCount, String lastMessageAt)`.
  - `MessagePageDto(List<MessageDto> messages /* always oldest first */, boolean hasMore, Long otherLastReadMessageId)`.
  - `SendMessageRequest(@NotNull MessageType type, @Size(max=4000) String body, @Size(max=1024) String mediaUrl, Long replyToId, @Size(max=64) String clientId)`.
  - `ReadRequest(@NotNull Long lastMessageId)`.
  - `UnreadDto(int conversations)`.
- **Endpoints** (all authenticated; `{userId}` is always the **other** user):
  - `GET users?query=&page&perPage`: paged `ChatUserDto` of every user except the caller.
    - `query` matches name or email with case-insensitive `ILIKE`, and `%`/`_` are escaped;
    - ordered by name.
  - `GET users/{id}`: `ChatUserDto`, or 404 "User not found.".
  - `GET conversations?page&perPage`: paged `ConversationDto` for the caller's conversations that have at least one message, ordered by `last_message_at` DESC.
    - `unreadCount` counts the other user's non-deleted messages with id greater than the caller's `last_read_message_id` (or all of them when there is no read row).
    - No N+1: other users, last messages and unread counts are loaded in a bounded number of queries per page.
  - `GET conversations/unread-count`: `UnreadDto`, the number of conversations with `unreadCount > 0`.
  - `GET conversations/{userId}/messages?before=&after=&limit=`: `MessagePageDto`.
    - `limit` defaults to 30 and is clamped to 1..50. Sending both `before` and `after` → 422 on `after`.
    - With neither: the newest `limit` messages.
    - With `before=id`: the `limit` messages just older than `id`.
    - With `after=id`: messages newer than `id`, up to 200.
    - `hasMore` says whether more exist in that direction.
    - An existing user with no conversation yet gets `messages: []`, `hasMore: false`, `otherLastReadMessageId: null`. An unknown user → 404 "User not found.".
  - `POST conversations/{userId}/messages`, body `SendMessageRequest`, returns `MessageDto`.
    - Sending to yourself → 422 on `userId`: "You can't message yourself.". An unknown user → 404.
    - Content rules by type:
      - `TEXT`: non-blank `body`;
      - `IMAGE`, `VIDEO`, `VOICE`: `mediaUrl` (see Global Constraints);
      - `FILE`: `mediaUrl`, plus `body` as the file name, 1–255 characters;
      - `CONTACT`: `body` is JSON `{"name":"..","phone":".."}`, with name 1–100 and phone 1–30;
      - `LOCATION`: `body` is `"<lat>,<lng>"`, both decimal, lat in −90..90, lng in −180..180.
    - Rule violations → 422 on `body` or `mediaUrl`, with "Upload the file first." for a media URL failing the ownership or type check.
    - `replyToId` must be a message in the same conversation; otherwise 422 on `replyToId`.
    - A `clientId` already used by this sender returns the existing message unchanged, with no second row and no second event.
    - Otherwise, in one transaction:
      - get or create the conversation (`user_a_id` = the lower id), using `INSERT ... ON CONFLICT DO NOTHING` and then a select, so concurrent first messages don't collide;
      - insert the message;
      - set `last_message_at`;
      - move the sender's read pointer to the new message;
      - publish `MessageSentEvent(long messageId)`.
  - `POST conversations/{userId}/read`, body `ReadRequest`, returns `data: null`.
    - The message must belong to that conversation, else 422 on `lastMessageId`.
    - The pointer only moves forward: `GREATEST`.
    - Publishes `ConversationReadEvent(long conversationId, long readerId, long lastMessageId)` only when the pointer moved.
  - `DELETE messages/{id}`, returns `data: null`.
    - Only the sender may delete; anyone else gets 404 "Message not found.".
    - Sets `deleted_at`. Deleting twice is still 200.
    - Publishes `MessageDeletedEvent(long messageId)` the first time only.

- [ ] **Step 1: Write failing tests in `ChatIT`:**
  - `firstMessageCreatesConversation`:
    - A sends "hi" to B, and the response has `type == "TEXT"` and `body == "hi"`;
    - B's `GET conversations` shows one row with `otherUser.id == A`, `lastMessage.body == "hi"` and `unreadCount == 1`;
    - A's row shows `unreadCount == 0`.
  - `resendingSameClientIdReturnsSameMessage` (Review Focus 1): the same body with `clientId "c-1"` sent twice gives the same `$.data.id`, and the conversation holds 1 message.
  - `historyPagesBackwardsOldestFirst`:
    - 35 messages, then `GET` with no cursor gives 30 messages, oldest first, and `hasMore == true`;
    - `before=<first id>` gives the remaining 5 and `hasMore == false`;
    - `after=<id of message 33>` gives messages 34 and 35.
  - `readMovesForwardOnly`: B reads up to message 3, then sends read 2, and A's `GET messages` still shows `otherLastReadMessageId == id3`. B's unread count is 0 at the end.
  - `foreignMediaUrlIs422` (Review Focus 4): A uploads a PNG, and B sending `IMAGE` with A's URL gets 422 on `mediaUrl`. A sending it as `VIDEO` also gets 422 (type mismatch).
  - `replyFromOtherConversationIs422` (Review Focus 4): a reply to a message from the A–C conversation, sent in A–B, gets 422 on `replyToId`.
  - `replyCarriesPreview`: replying to an IMAGE message gives `$.data.replyTo.preview == "Photo"`.
  - `deletedMessageHidesContent`:
    - A deletes their message, and B's `GET messages` shows `deleted == true` with `body` and `mediaUrl` null;
    - B deleting A's message gets 404.
  - `contactAndLocationValidated`:
    - `LOCATION` "30.05,31.23" → 200, and "200,1" → 422;
    - `CONTACT` `{"name":"Sam","phone":"0100"}` → 200, and "not json" → 422.
  - `cannotMessageSelf` → 422; `unknownUserIs404`.
  - `usersListExcludesMeAndSearches`: with users "Alice", "Bob" and the caller, `?query=ali` gives only Alice, and an unfiltered list has 2 rows.
- [ ] **Step 2: Run** `./gradlew test --tests '*ChatIT'`. Expected: FAIL.
- [ ] **Step 3: Implement.** Events are plain records published with `ApplicationEventPublisher`. No listener exists yet; Task 3 adds them.
- [ ] **Step 4: Run** `./gradlew test`. Expected: all PASS. If a dev database exists, Flyway applies V3 on the next `bootRun`; nothing to delete.
- [ ] **Step 5: Commit** `git commit -m "backend: conversations and messages"`

---

### Task 3: Live WebSocket — frames, presence, typing, read receipts, chat pushes

**Files:**
- Create: `chat/ws/{WebSocketConfig,TokenHandshakeInterceptor,ChatSocketHandler,ChatSocketRegistry,ChatFrameListener,PresenceService}.java`, `chat/ChatPushListener.java`.
- Modify:
  - `security/SecurityConfig.java`: permit `/ws`, because the handshake interceptor authenticates;
  - `security/TokenService.java`: `revoke` and `revokeAll` publish `TokenRevokedEvent(String tokenHash /* null for revokeAll */, long userId)`. `chat/ws` handles it with `@TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)` and calls `ChatSocketRegistry.closeForTokenHash` or `closeForUser`, so `security` never imports `chat`;
  - `build.gradle.kts`: `spring-boot-starter-websocket`.
- Test: `chat/ChatSocketIT.java` (`@SpringBootTest(webEnvironment = RANDOM_PORT)`, a real `StandardWebSocketClient`; follow `common/RealHttpIT` for the setup).

**Interfaces:**
- **Handshake:**
  - The app connects to `ws://<host>/ws` with header `Sec-WebSocket-Protocol: bearer,<token>`. The interceptor splits on commas and trims.
  - It authenticates through `TokenService.authenticate`. On failure it answers HTTP 401 and returns `false`.
  - The handler declares the subprotocol `bearer`, so the response echoes `Sec-WebSocket-Protocol: bearer`.
  - Session attributes: `userId`, and `tokenHash` (SHA-256 hex, the same as `access_tokens`).
- **Registry:**
  - `ChatSocketRegistry` keeps `userId → sessions`. Each session is wrapped in `ConcurrentWebSocketSessionDecorator` (send limit 10 s, buffer 512 KB).
  - Methods:
    - `sendTo(long userId, Object frame)`: JSON with the app's `ObjectMapper`; failures are logged, and that session is closed and dropped;
    - `isOnline(long userId)`;
    - `closeForTokenHash(String hash)`;
    - `closeForUser(long userId)`.
  - The text message size limit is 8 KB. An unparsable or unknown client frame is ignored, not closed.
- **Server → client frames** (JSON objects with `type`):
  - `{"type":"message","message":MessageDto}`: to both participants' sockets, including the sender's other devices.
  - `{"type":"deleted","conversationId":..,"messageId":..}`: to both.
  - `{"type":"read","conversationId":..,"userId":<reader>,"lastMessageId":..}`: to both.
  - `{"type":"typing","fromUserId":..}`: to the target only.
  - `{"type":"presence","userId":..,"online":true|false,"lastSeenAt":"..."|null}`: to everyone who has a conversation with that user.
- **Client → server frames:**
  - `{"type":"typing","toUserId":..}`: forwarded, at most once per 2 s per (from, to) pair. Typing to yourself is ignored.
  - `{"type":"read","userId":<other>,"lastMessageId":..}`: same effect as the REST read; errors are ignored.
- **Presence (`PresenceService`):**
  - The first socket of a user sets `users.status = ONLINE` and broadcasts online.
  - Closing the last socket sets `OFFLINE` and `last_seen_at = now()`, then broadcasts offline.
  - At startup, every user is set to `OFFLINE`, because sockets don't survive a restart.
- **Event listeners:**
  - `ChatFrameListener` runs `@TransactionalEventListener(AFTER_COMMIT)` on `MessageSentEvent`, `MessageDeletedEvent` and `ConversationReadEvent`. It loads the DTO and sends the frames above. It is synchronous; sockets are fast, and the registry swallows errors.
  - `ChatPushListener` runs `AFTER_COMMIT` + `@Async("pushExecutor")` on `MessageSentEvent`. It pushes to the recipient **only when they have no open socket**, as `Push("CHAT", senderName, preview, {category: "CHAT", action: "new_message", conversation_id, sender_id, sender_name, message_id}, "chat")`.

- [ ] **Step 1: Write failing tests in `ChatSocketIT`.** Use a small helper that connects with a token and collects frames into a `BlockingQueue<String>`; wait with Awaitility up to 5 s.
  - `handshakeEchoesBearerProtocol`: connecting as A succeeds, and `session.getAcceptedProtocol() == "bearer"`.
  - `badTokenIsRefused`: connecting with token `nope` fails (the handshake throws, or the future completes exceptionally).
  - `restMessageArrivesLiveOnBothSides`:
    - A and B are connected, and A sends "hi" to B over REST (`TestRestTemplate`);
    - B gets `type == "message"` with `message.body == "hi"`, and A's socket also gets it.
  - `typingIsForwardedAndThrottled`: A sends two typing frames to B within 100 ms, and B receives exactly one `typing` with `fromUserId == A` in 1 s.
  - `presenceBroadcastToPartners`:
    - A and B already have a conversation, and B is connected;
    - A connects, and B gets `presence online:true` for A;
    - A disconnects, and B gets `online:false` with `lastSeenAt` set; `GET users/{A}` shows `online == false`.
  - `logoutClosesSocketAndBlocksReconnect` (Review Focus 3): A connects, then `POST auth/logout` with that token; the socket closes within 5 s, and reconnecting with the same token is refused.
  - `offlineRecipientGetsPushOnlineDoesNot`:
    - B registers device `b-tok` and is not connected, and A sends a message;
    - the `FakePushSender` gets `["b-tok"]` with `data.action == "new_message"`, title = A's name, and `body == "hi"`;
    - then B connects, A sends again, and no second push arrives within 1 s.
- [ ] **Step 2: Run** `./gradlew test --tests '*ChatSocketIT'`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test`. Expected: all PASS, with no flaky runs; run `--rerun-tasks` twice.
- [ ] **Step 5: Manual smoke.**
  - `./gradlew bootRun`, then log in as buyer and seller with curl;
  - connect a client: there is no `wscat` on this machine, so use the IT helper or a throwaway JShell script, and don't commit it;
  - send over REST and see the frame. The backend log shows `push (logging): category=CHAT user=<id> tokens=1` when the recipient registered a device and is offline.
- [ ] **Step 6: Commit** `git commit -m "backend: live chat websocket, presence, typing, chat pushes"`

---

### Task 4: Stories

**Files:**
- Create: `story/{Story,StoryRepository,StoryService,StoryController,StoryCleanup}.java`, `story/dto/{StoryDto,StoryUserDto,CreateStoryRequest}.java`.
- Modify: `MarktInHomeApplication.java` (`@EnableScheduling`).
- Test: `story/StoryIT.java`.

**Interfaces:**
- **DTOs:**
  - `StoryDto(long id, String imageUrl, String createdAt, String expiresAt)`;
  - `StoryUserDto(UserRef user, boolean mine, List<StoryDto> stories /* oldest first */)`;
  - `CreateStoryRequest(@NotBlank @Size(max=1024) String imageUrl)`.
- **Endpoints:**
  - `GET stories` returns `List<StoryUserDto>` for the caller and every user who shares a conversation with the caller, only for users with at least one story where `expires_at > now()`.
    - The caller's entry comes first, when they have one. The others are ordered by their newest story, DESC.
    - Bounded queries: one for the partner ids, one for the stories.
  - `POST stories`, body `CreateStoryRequest`, returns `StoryDto`.
    - The image must be the caller's own `image/*` upload, else 422 on `imageUrl`: "Upload the image first.".
    - `expires_at = created_at + 24 h`.
  - `DELETE stories/{id}` returns `data: null`. Owner only; anyone else gets 404 "Story not found.".
- **Cleanup:** `StoryCleanup` is `@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")` and deletes rows with `expires_at <= now()`. It is disabled in tests with `app.story-cleanup.enabled=false` (`@ConditionalOnProperty`, default true).

- [ ] **Step 1: Write failing tests in `StoryIT`:**
  - `partnersSeeStoriesStrangersDont`:
    - A posts a story, and B has a conversation with A while C doesn't;
    - B's `GET stories` has A's entry with `mine == false`, C's list is empty, and A's own list has `[0].mine == true`.
  - `expiredStoryHidden` (Review Focus 5): set a story's `expires_at` to 1 minute ago with JDBC, and it is absent from `GET stories` even though the row still exists.
  - `storyNeedsOwnImageUpload`: someone else's upload URL gives 422 on `imageUrl`, and so does an own PDF upload.
  - `deleteOwnOnly`: B deleting A's story gets 404; A deleting it gets 200, after which it's gone.
  - `cleanupDeletesExpired`: call `StoryCleanup.run()` directly, and the expired row is deleted while the live one stays.
- [ ] **Step 2: Run** `./gradlew test --tests '*StoryIT'`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test --rerun-tasks`. Expected: every test in the project passes. Swagger UI lists the new endpoints.
- [ ] **Step 5: Commit** `git commit -m "backend: stories"`
