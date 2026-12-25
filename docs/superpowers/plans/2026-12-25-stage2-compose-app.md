# Stage 2 Compose App (chat + stories + push) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add live one-to-one chat (text, photo, video, voice, PDF, contact, location, reply, delete, seen, typing, online status), stories, and push notifications to the stage 1 app in `compose-app/`.

**Architecture:** Same layers as stage 1, copied from ResturantKMP: `XApiService` → `XRepo`/`XRepoImpl` → `XUseCase` → `BaseViewModel`. A single `ChatSocket` in `data` keeps one WebSocket open while the app is in the foreground and a user is signed in. It reconnects with backoff, and its events reach ViewModels through `ChatRepo.socketEvents`. Push follows ResturantKMP's `PushRegistration` / `PushSync` / messaging-service pattern. Firebase is wired only when `composeApp/google-services.json` exists, so the app builds and runs without it.

**Tech Stack:** stage 1's, plus:
- `io.ktor:ktor-client-websockets` (Ktor 3.6.3);
- `androidx.media3:media3-exoplayer` and `media3-ui` 1.11.2;
- `io.coil-kt.coil3:coil-video` 3.4.0;
- Firebase BOM 35.3.0 with `firebase-messaging`, and the `com.google.gms.google-services` plugin 4.4.2.

If BOM 35.3.0 doesn't build with AGP 8.13.2 / compileSdk 37, step down major versions to the newest that does, and record it.

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md`, sections 7.5, 8 and 8.4. **API contract:** `docs/superpowers/plans/2026-12-25-stage2-backend.md`, which defines every endpoint, DTO and socket frame used here. Stage 1 rulings are in `docs/superpowers/stage1-followups.md`.

## Global Constraints

- **Stage 1 app constraints still bind.** They are in `docs/superpowers/plans/2026-12-25-stage1-compose-app.md`, Global Constraints, and the main ones are:
  - ResturantKMP patterns;
  - the `suspend fun x(..., response: (RequestState<...>) -> Unit)` shape, emitting `Loading` first;
  - `BaseViewModel` with Koin `factory`;
  - nullable optional fields;
  - strings in `strings.xml`;
  - Feather icons via `AppIcons`;
  - screens under `ui/user/screens/<area>/`, each tab with its own navigator;
  - **screens hold only `java.io.Serializable` params**;
  - errors shown only through `getErrorMessage` / `toErrorDisplay`;
  - JVM 17.
- **Device installs:** never run `installDebug`. Install with `adb -s <serial> install -r`.
- **The owner's phone** (`R5CX73Y3DLV`): never open the photo, video, file or contact pickers there, never record audio, never take screenshots of the gallery. Every media flow is tested on the emulator only. (Stage 1 incident: a personal photo was uploaded by mistake.)
- **Socket URL:** `Constants.HOST` with `http` → `ws` and `https` → `wss`, plus `ws`. The handshake header is `Sec-WebSocket-Protocol: bearer,<token>`, exactly as `clientWebSocket` in the eslam-skill reference `HttpClientConnection.kt`. Copy that function into `data/HttpClientConnection.kt` and add `pingInterval = 20.seconds`.
- **Message preview text** is shared with the backend: "Photo", "Video", "Voice message", the file name, the contact name, "Location", and "This message was deleted".
- **Media limits** match the backend:
  - images are re-encoded to JPEG, through the existing `ImagePicker`;
  - video must be `video/mp4` and ≤ 50 MB, otherwise "This video format isn't supported." / "The file is too large.";
  - voice is AAC in MP4 (`audio/mp4`, `.m4a`), at most 5 minutes;
  - files are PDF only, ≤ 50 MB.
- **Glint in stage 2:** only `AutoSkeleton` on the conversations list's first load, using the stage 1 pattern (`isLoading = true` initially and skeleton content not clickable). Nothing else.

## Review Focus

1. **Socket drops and comes back** (Wi-Fi change, server restart): it reconnects with backoff, and an open chat then fetches `after=<newest id>`, so messages sent during the gap appear without a manual refresh. Test: Task 3 `reconnectFetchesMissedMessages`.
2. **A send fails or the network dies mid-send:** the bubble shows as failed with Retry, and Retry reuses the same `clientId`, so the server never stores it twice. Test: Task 3 `retryReusesClientId`.
3. **The same message arrives over the socket and in the REST response** (and on the sender's other devices): it shows once, in order. Test: Task 3 `socketEchoAndResponseShowOnce`.
4. **The token is revoked while the socket is reconnecting:** a handshake 401 signs the user out once through `SessionExpiry` and stops reconnecting, instead of retrying forever. Test: Task 1 `handshake401StopsAndExpiresSession`.
5. **Notifications:**
   - a push for the chat that is open on screen shows no notification;
   - tapping a chat notification opens that chat, even from a cold start.

   Tests: Task 6 `notificationSuppressedForOpenChat`, `tapDestinationFromPushData`.

---

## File structure

```
compose-app/
├── domain/src/commonMain/kotlin/com/doubleclick/domain/
│   ├── model/chat/{ChatUser,Conversation,Message,MessageType,ReplyPreview,MessagePage,SendMessageRequest,
│   │               ReadRequest,UnreadCount,ContactCard,ChatSocketEvent}.kt
│   ├── model/story/{Story,StoryUser,CreateStoryRequest}.kt, model/device/DeviceRequest.kt, model/auth/LogoutRequest.kt
│   ├── notification/{PushEvent,PushPayload,PushPolicy}.kt
│   ├── repo/{ChatRepo,StoryRepo}.kt (+ UserRepo.registerDevice, AuthRepo.logout(deviceToken))
│   └── usecase/{ChatUseCase,StoryUseCase,ConversationsPager,ChatUsersPager}.kt
├── data/src/commonMain/kotlin/com/doubleclick/data/
│   ├── ChatSocket.kt, ChatFrames.kt, ReconnectPolicy.kt, PushRegistration.kt
│   ├── remote/{ChatApiService,StoryApiService}.kt (+ UserApiService.registerDevice)
│   └── repo/{ChatRepoImpl,StoryRepoImpl}.kt
└── composeApp/src/
    ├── commonMain/.../core/chat/{ChatSocketLifecycle,OpenChat}.kt, core/media/{VideoPicker,PdfPicker,ContactPicker,
    │   VoiceRecorder,MediaPlayer,ExternalOpener,CurrentLocation}.kt (expect), core/push/{PushSync,PushNavigation}.kt
    ├── commonMain/.../ui/user/screens/chat/{conversations,chat,users,stories}/...
    ├── androidMain/.../core/media/*.android.kt, push/{MarktMessagingService,AndroidNotifications}.kt
    └── commonTest/.../chat/*, stories/*, push/*
```

---

### Task 1: Chat data layer and the live socket

**Files:**
- Create:
  - the domain `model/chat/*`, `model/story/*`, `model/device/DeviceRequest.kt` and `model/auth/LogoutRequest.kt`;
  - `repo/{ChatRepo,StoryRepo}.kt`, `usecase/{ChatUseCase,StoryUseCase,ConversationsPager,ChatUsersPager}.kt`;
  - the data files `ChatSocket.kt`, `ChatFrames.kt`, `ReconnectPolicy.kt`, `remote/{ChatApiService,StoryApiService}.kt`, `repo/{ChatRepoImpl,StoryRepoImpl}.kt`.
- Modify:
  - `data/HttpClientConnection.kt`: add `clientWebSocket`;
  - `UserApiService`, `UserRepo`, `UserUseCase`: add `registerDevice`;
  - `AuthApiService`, `AuthRepo`, `AuthUseCase`: `logout(deviceToken: String?)`;
  - `gradle/libs.versions.toml` and `data/build.gradle.kts`: websockets;
  - `core/di/AppModule.kt`: `single { ChatSocket(get()) }`, plus the new services, repos and use cases.
- Create: `composeApp/.../core/chat/ChatSocketLifecycle.kt`, a composable placed once inside the signed-in root that calls `chatSocket.start()` on lifecycle `ON_START` and `stop()` on `ON_STOP` and on dispose.
- Test: `commonTest/.../chat/{ChatFramesTest,ReconnectPolicyTest}.kt`.

**Interfaces:**
- **Models** mirror the backend DTOs field for field:
  - `MessageType` has `@SerialName` values `TEXT`, `IMAGE`, `VIDEO`, `VOICE`, `FILE`, `CONTACT`, `LOCATION`, plus `UNKNOWN` as the coerced default;
  - `ContactCard(name, phone)` is `@Serializable` and encoded into `body`;
  - `MessagePage(messages, hasMore, otherLastReadMessageId: Long?)`.
- **`sealed interface ChatSocketEvent`** has these cases:
  - `Connected`;
  - `Disconnected`;
  - `MessageReceived(message: Message)`;
  - `MessageDeleted(conversationId: Long, messageId: Long)`;
  - `Read(conversationId: Long, userId: Long, lastMessageId: Long)`;
  - `Typing(fromUserId: Long)`;
  - `Presence(userId: Long, online: Boolean, lastSeenAt: String?)`.
- **`ChatFrames`:**
  - `fun parseFrame(text: String): ChatSocketEvent?` returns null for unknown types or bad JSON, and never throws;
  - `fun typingFrame(toUserId: Long): String`;
  - `fun readFrame(userId: Long, lastMessageId: Long): String`.
- **`ReconnectPolicy`:**
  - `fun delayFor(attempt: Int): Duration` gives 1, 2, 4, 8, 16 and then 30 s for every later attempt;
  - `fun shouldRetry(failure: Throwable): Boolean` is false when the failure is a handshake with status 401.
- **`ChatSocket(settingsManager)`:**
  - properties `events: SharedFlow<ChatSocketEvent>` (`extraBufferCapacity = 64`) and `connected: StateFlow<Boolean>`;
  - functions `start()`, `stop()`, `sendTyping(toUserId)` and `sendRead(userId, lastMessageId)`;
  - sends are dropped silently while disconnected;
  - its own `CoroutineScope(SupervisorJob() + Dispatchers.Default)`;
  - the attempt count resets after a successful connect;
  - on a 401 handshake it calls the existing `SessionExpiry` path once and stops;
  - it never connects without a token.
- **`ChatRepo` / `ChatUseCase`:**
  - `getConversations(page)` → `ApiPagedResponse<Conversation>`;
  - `getUnreadCount` → `ApiBaseResponse<UnreadCount>`;
  - `getUsers(query, page)` → `ApiPagedResponse<ChatUser>`;
  - `getUser(id)` → `ApiBaseResponse<ChatUser>`;
  - `getMessages(userId, before: Long?, after: Long?)` → `ApiBaseResponse<MessagePage>`;
  - `send(userId, request: SendMessageRequest)` → `ApiBaseResponse<Message>`;
  - `markRead(userId, lastMessageId)` and `deleteMessage(id)` → `ApiBaseResponse<Unit?>`;
  - `val socketEvents: Flow<ChatSocketEvent>`, `fun sendTyping(toUserId)`, `fun sendRead(userId, lastMessageId)`.
- **`StoryRepo`:** `getStories` → `List<StoryUser>`; `create(imageUrl)` → `Story`; `delete(id)`.
- **Pagers:** `ConversationsPager` and `ChatUsersPager` reuse stage 1's `Pager<Q,T>`.

- [ ] **Step 1: Write failing tests:**
  - `ChatFramesTest.parsesEveryServerFrame`: one JSON sample per frame type from backend plan Task 3, each mapped to its event with the right fields. `{"type":"weird"}` and `"not json"` give null.
  - `typingFrameShape`: `typingFrame(7)` decodes to `{"type":"typing","toUserId":7}`.
  - `ReconnectPolicyTest.backoffCapsAt30s`: attempts 0..7 give 1, 2, 4, 8, 16, 30, 30, 30 seconds.
  - `handshake401StopsAndExpiresSession` (Review Focus 4): `shouldRetry` is false for a 401 handshake failure (build the exception the way Ktor reports it: read the Ktor 3.6.3 source for the handshake failure type and message, and match on status, not on wording only), and true for an `IOException`.
- [ ] **Step 2: Run** `cd compose-app && ./gradlew :composeApp:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement.** Place `ChatSocketLifecycle()` inside the signed-in branch of `App.kt`, so it is keyed by the session restart like the rest.
- [ ] **Step 4: Run** the tests and `:composeApp:assembleDebug`. Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 5: Manual check:**
  - start the backend and the emulator, then log in;
  - the backend log shows the handshake;
  - stopping the backend shows reconnect attempts with growing gaps in logcat (no tokens logged), and restarting it reconnects.
- [ ] **Step 6: Commit** `git commit -m "compose-app: chat data layer and live socket"`

---

### Task 2: Conversations list, people list, and entry points

**Files:**
- Create:
  - `ui/user/screens/chat/conversations/{ConversationsScreen,ConversationsState,ConversationsEvent,ConversationsViewModel}.kt`;
  - `ui/user/screens/chat/users/{ChatUsersScreen,ChatUsersState,ChatUsersEvent,ChatUsersViewModel}.kt`;
  - `ui/user/screens/chat/ChatBadgeUpdates.kt` (modelled on `CartBadgeUpdates`);
  - `ui/user/screens/chat/components/{ConversationRow,Avatar,OnlineDot}.kt`;
  - `core/chat/OpenChat.kt`: `object OpenChat { val peerId: MutableStateFlow<Long?> }`.
- Modify:
  - `UserNavigation.kt`: `openConversations()`, `openChat(userId: Long)`, `openChatUsers()`;
  - Home: a message icon with an unread badge in the search bar row;
  - Profile: a "Messages" row;
  - the product page: a "Message seller" button, hidden on your own product;
  - order details: "Message buyer" or "Message seller", depending on `asSeller`;
  - `strings.xml`, `AppModule.kt`.
- Test: `commonTest/.../chat/{ConversationsViewModelTest,FakeChatRepo}.kt`.

**Interfaces:**
- **`ConversationsState`:**
  - fields: `items: List<Conversation>`, the paging fields, `isLoading = true`, `isLoadingMore`, `error`, `loadMoreError`;
  - events: `LoadMore`, `Retry`, `Refresh`.
- **The ViewModel collects `socketEvents`:**
  - `MessageReceived`:
    - moves that conversation to the top and sets its `lastMessage`;
    - adds 1 to `unreadCount` when the sender is the peer and `OpenChat.peerId != peer`;
    - when the conversation isn't in the list, it reloads page 1.
  - `Read` by me (from another device): sets that row's `unreadCount` to 0.
  - `Presence`: updates `otherUser.online` and `lastSeenAt`.
  - `MessageDeleted` of a row's last message: shows "This message was deleted".
  - `Connected`: refreshes page 1, to catch the gap.
- **Rows:** avatar with an online dot, name, the preview text (Global Constraints), the time, and an unread badge. Tapping opens `ChatScreen(userId)`.
  - The empty state reads "No messages yet" and has a "Start a chat" button that opens `ChatUsersScreen`. A FAB does the same.
  - The stories row slot sits above the list; Task 5 fills it.
- **`ChatUsersScreen`:** a search field with a 300 ms debounce and a paged list. Tapping a user opens the chat.
- **`ChatBadgeUpdates`:** holds the unread conversation count for the Home icon. It refreshes on `MessageReceived`, `Read` and `Connected`, and when the Home tab is shown.

- [ ] **Step 1: Write failing tests:**
  - `loadsFirstPageOnStart`.
  - `incomingMessageMovesRowToTopAndCountsUnread`: rows A, B; a `MessageReceived` from B puts B first with `unreadCount + 1`.
  - `openChatDoesNotCountUnread`: `OpenChat.peerId = B`, and the same event leaves the unread count unchanged.
  - `unknownConversationReloadsFirstPage`: a message from C, who is not in the list, makes the fake receive a page-1 request.
  - `presenceUpdatesOnlineDot`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests. Expected: PASS. Manual check on the emulator:
  - the Home icon opens the conversations list, with a skeleton while it loads;
  - "Start a chat" leads to search, and tapping a user opens a placeholder chat screen, which Task 3 replaces;
  - "Message seller" on a product opens the chat with that seller.
- [ ] **Step 5: Commit** `git commit -m "compose-app: conversations, people list, chat entry points"`

---

### Task 3: Chat screen — text, history, reply, delete, seen, typing, presence, retry

**Files:**
- Create:
  - `ui/user/screens/chat/chat/{ChatScreen,ChatState,ChatEvent,ChatViewModel}.kt`;
  - `ui/user/screens/chat/chat/components/{MessageBubble,ReplyBar,ChatInput,DateDivider,SeenTicks}.kt`;
  - `ui/user/screens/chat/chat/ChatMessageUi.kt`.
- Test: `commonTest/.../chat/ChatViewModelTest.kt`.

**Interfaces:**
- **`ChatScreen(userId: Long)`:** the ViewModel takes `userId` through `parametersOf`, and the screen uses `koinScreenModel` (stage 1 ruling 10).
- **`ChatMessageUi(message: Message, sendState: SendState, localKey: String)`**, with `enum class SendState { SENT, SENDING, FAILED }`. `localKey` is the `clientId` for messages sent from here, otherwise `"id:<id>"`.
- **`ChatState`:**
  - fields: `peer: ChatUser?`, `items: List<ChatMessageUi>` (oldest first), `isLoading = true`, `isLoadingOlder`, `hasMore`, `error`, `message`, `input: String`, `replyTo: Message?`, `peerTyping: Boolean`, `peerLastReadId: Long?`;
  - events: `InputChanged(text)`, `SendText`, `Retry(localKey)`, `LoadOlder`, `ReplyTo(message)`, `CancelReply`, `Delete(messageId)`, `Opened`, `Closed`.
  - Task 4 adds the media events.
- **Behavior:**
  - `stateOnStart`: load the peer (`getUser`) and the newest page.
  - `Opened` sets `OpenChat.peerId = userId`; `Closed` clears it.
  - **Sending text:**
    - make a `clientId` (a random UUID string, via `kotlin.uuid.Uuid`);
    - append a `SENDING` bubble at once;
    - call `send`;
    - on success, replace the bubble by `localKey`;
    - on error, mark it `FAILED`;
    - an empty or whitespace input does nothing.
  - `Retry` re-sends the stored request with the **same** `clientId`.
  - **Merging:** every incoming message, from REST or the socket, merges by id. A merge that matches a pending bubble's `clientId` replaces that bubble. Never duplicate.
  - **Reading:** when a peer message is in the list and the screen is open, call `markRead(userId, newestPeerId)` at most once per new id. A peer `Read` event updates `peerLastReadId`. My message shows double ticks when `id <= peerLastReadId`.
  - **Typing:**
    - `InputChanged` sends `sendTyping` at most once per 3 s;
    - a `Typing` event from the peer sets `peerTyping = true` for 5 s;
    - a newer event extends the 5 s window;
    - a message from the peer clears it.
  - **Reconnect:** `Connected` fetches `after = newest known id` and merges the result.
  - **Delete and reply:**
    - long-press on your own message offers Reply, Copy and Delete (with a confirmation dialog); on others' messages it offers Reply and Copy;
    - `MessageDeleted` marks the bubble deleted;
    - a reply shows a quoted `replyTo` preview in the bubble and a `ReplyBar` above the input.
  - The header shows the peer's avatar, name, and "online" / "typing…" / "last seen <time>".
- **Layout:**
  - a `LazyColumn` with `reverseLayout = true`;
  - date dividers per day;
  - "Load older" triggers near the top (the stage 1 `Paging.kt` helper);
  - the keyboard pushes the input up (`imePadding`).

- [ ] **Step 1: Write failing tests** with `FakeChatRepo` (socket events through a `MutableSharedFlow`) and `StandardTestDispatcher`:
  - `sendShowsPendingThenSent`.
  - `retryReusesClientId` (Review Focus 2): the first send errors and the bubble is `FAILED`; `Retry` makes the fake get a second request with the identical `clientId`; the success leaves 1 bubble, `SENT`.
  - `socketEchoAndResponseShowOnce` (Review Focus 3): the socket `MessageReceived` with the server id **before** the REST response, then the response, gives exactly 1 item; the reverse order also gives 1.
  - `reconnectFetchesMissedMessages` (Review Focus 1): items up to id 10; `Connected` makes the fake receive `getMessages(after = 10)`; the returned 11 and 12 are appended in order.
  - `peerTypingClearsAfter5s`: advance the virtual time by 5 s.
  - `typingSentAtMostEvery3s`: 5 `InputChanged` within 1 s give 1 `sendTyping`.
  - `markReadOncePerNewPeerMessage`.
  - `deleteMarksBubbleDeleted`.
  - `loadOlderPrependsWithoutDuplicates`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests. Expected: PASS. Manual check on the emulator, as buyer, chatting with the seeded seller:
  - send text;
  - as the seller, send through curl (`POST conversations/{buyerId}/messages`) and see it appear live;
  - as the seller, mark it read through curl and see the double ticks;
  - reply, then delete;
  - stop the backend for 20 s, send while it's down (the bubble fails), start the backend, tap Retry: one copy.
- [ ] **Step 5: Commit** `git commit -m "compose-app: chat screen"`

---

### Task 4: Media messages — photo, video, voice, PDF, contact, location

**Files:**
- Create `expect` APIs in `composeApp/.../core/media/`, each with an Android `actual` and an iOS stub that throws `NotImplementedError`:
  - `rememberVideoPicker(onPicked: (PickedFile?) -> Unit)`, using `PickVisualMedia(VideoOnly)`;
  - `rememberPdfPicker(...)`, using `OpenDocument(arrayOf("application/pdf"))`;
  - `rememberContactPicker(onPicked: (ContactCard?) -> Unit)`, using `ACTION_PICK` on `CommonDataKinds.Phone.CONTENT_URI`, which needs no READ_CONTACTS permission;
  - `class VoiceRecorder` with `start()`, `stop(): PickedFile?`, `cancel()` and `val elapsed: StateFlow<Duration>`, using `MediaRecorder`, MPEG_4/AAC and a 5-minute limit. The RECORD_AUDIO permission is asked on the first press;
  - `class MediaPlayer`, a single shared media3 ExoPlayer: `play(url)`, `pause()`, `state: StateFlow<PlaybackState>`. Starting one stops the other;
  - `fun openExternal(target: ExternalTarget)`, with targets `Url(url)`, `Geo(lat, lng)` and `Dial(phone)`, through Android intents;
  - `suspend fun currentLocation(): LatLng?`, reusing the stage 1 fused-location code with its 15 s timeout.
- `PickedFile(bytes, fileName, mimeType)` generalizes `PickedImage`; keep `PickedImage` as it is.
- Create:
  - `ui/user/screens/chat/chat/components/{AttachSheet,ImageBubble,VideoBubble,VoiceBubble,FileBubble,ContactBubble,LocationBubble,VoiceRecordButton}.kt`;
  - `ui/user/screens/chat/media/{VideoPlayerScreen,ImageViewerScreen}.kt`, with Serializable params (the URL string).
- Modify:
  - `ChatEvent`, `ChatState`, `ChatViewModel`;
  - the `AndroidManifest.xml` permission RECORD_AUDIO;
  - `libs.versions.toml` and `composeApp/build.gradle.kts` (media3, coil-video); register Coil's `VideoFrameDecoder` in the Android image loader setup.
- Test: `commonTest/.../chat/ChatMediaTest.kt`.

**Interfaces:**
- **New events:**
  - `SendImage(PickedImage)`;
  - `SendFile(PickedFile, type: MessageType /* VIDEO | VOICE | FILE */)`;
  - `SendContact(ContactCard)`;
  - `SendLocation(lat: Double, lng: Double)`.
- **Media send flow:**
  - check the limits from Global Constraints first;
  - append a `SENDING` bubble showing "Uploading…";
  - call `UploadUseCase.upload`, then `send` with `mediaUrl = upload.url`; for FILE, `body` = the file name;
  - the pending item keeps the uploaded URL, so `Retry` after a failed send skips the upload and reuses the same `clientId`.
- **Bubbles:**
  - image: a thumbnail that opens `ImageViewerScreen`;
  - video: the first frame via coil-video plus a play icon, opening `VideoPlayerScreen`;
  - voice: play/pause, progress and duration;
  - file: a PDF icon and the name; tapping opens the URL externally;
  - contact: name, phone and a Call button (`Dial`);
  - location: "Location" plus the coordinates; tapping opens `Geo`.
- **The attach sheet** offers Photo, Video, PDF, Contact and Location. The mic button replaces Send while the input is empty: hold to record, release to send, and slide left to cancel.

- [ ] **Step 1: Write failing tests:**
  - `imageUploadsThenSendsWithUrl`: the upload fake returns `/files/x.jpg`, and send gets `type IMAGE` with that `mediaUrl`.
  - `tooLargeVideoRejectedBeforeUpload`: 51 MB of bytes gives a `message` and no upload call.
  - `nonMp4VideoRejected`: `video/3gpp` gives "This video format isn't supported.".
  - `retryAfterSendFailureSkipsUpload`: the upload succeeds, the send fails, then `Retry` gives 1 upload call in total, 2 send calls, and the same `clientId`.
  - `contactBodyIsJson`: `SendContact(ContactCard("Sam","0100"))` sends `body` that decodes back to the same card.
  - `locationBodyFormat`: `SendLocation(30.05, 31.23)` sends `body == "30.05,31.23"`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests. Expected: PASS. Manual check, **on the emulator only**:
  - send a photo, a short MP4 (push one with `adb push` first), a voice note (the emulator mic is fine), a PDF (push a small test PDF), a contact (create one in the emulator Contacts app), and a location (set it through the emulator controls);
  - each one plays or opens.
- [ ] **Step 5: Commit** `git commit -m "compose-app: media messages"`

---

### Task 5: Stories

**Files:**
- Create:
  - `ui/user/screens/chat/stories/{StoriesRow,StoriesRowViewModel,StoriesRowState,StoriesRowEvent}.kt`, placed at the top of `ConversationsScreen`;
  - `ui/user/screens/chat/stories/viewer/{StoryViewerScreen,StoryViewerState,StoryViewerEvent,StoryViewerViewModel}.kt`.
- Test: `commonTest/.../stories/{StoriesRowViewModelTest,StoryViewerViewModelTest}.kt`.

**Interfaces:**
- **`StoriesRow`:**
  - The first item is "Your story". It shows your avatar with a "+" badge when you have no story, and your newest story ring when you do.
  - Tapping "+" picks an image through the existing `ImagePicker`, uploads it, and calls `create`, then reloads.
  - Every other item is a user avatar with a ring; tapping opens the viewer.
  - Events: `Load`, `AddStory(PickedImage)`. A pending upload shows a progress ring.
- **`StoryViewerScreen(startUserId: Long)`:**
  - The ViewModel reloads `getStories` itself; it doesn't take the list as a parameter.
  - It shows one story at a time with segmented progress bars for the current user, 5 s per story, on a fullscreen image with the user's name and the story's age.
  - Tap right for the next story, tap left for the previous; hold to pause.
  - After the user's last story it moves to the next user; after the last user it closes.
  - Your own story has a Delete action (with confirmation); after deleting, it moves to the next story or closes.
  - Events: `Next`, `Previous`, `Pause`, `Resume`, `Delete`, `Tick`. Time comes from a ViewModel ticker, so tests can use virtual time.

- [ ] **Step 1: Write failing tests:**
  - `addStoryUploadsThenCreates`.
  - `viewerStartsAtRequestedUser`: users [me, A, B] and `startUserId = A`, so the viewer opens at A's first story.
  - `advancesToNextUserAfterLastStory`.
  - `closesAfterLastUser`: `state.closed == true`.
  - `autoAdvanceAfter5s`: advance virtual time by 5 s, and the next story shows; while `Pause` is active, nothing advances.
  - `deleteOwnStoryRemovesIt`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests. Expected: PASS. Manual check on the emulator:
  - add a story; it shows in the row;
  - as the seller (curl `POST stories` with an uploaded image), the story appears for the buyer after the row reloads;
  - view it; delete your own.
- [ ] **Step 5: Commit** `git commit -m "compose-app: stories"`

---

### Task 6: Push notifications and the end-to-end run

**Files:**
- Create:
  - domain `notification/{PushEvent,PushPayload,PushPolicy}.kt`;
  - data `PushRegistration.kt`, a copy of ResturantKMP's `data/PushRegistration.kt` minus language (`deviceToken` only);
  - composeApp `core/push/{PushSync,PushNavigation,NotificationPermissionRequester}.kt`;
  - androidMain `push/{MarktMessagingService,AndroidNotifications}.kt`.
- Modify:
  - `composeApp/build.gradle.kts`: Firebase BOM and messaging, and apply `com.google.gms.google-services` **only when** `file("google-services.json").exists()`;
  - the root `build.gradle.kts`: plugin declared `apply false`;
  - `.gitignore`: `composeApp/google-services.json`;
  - `AndroidManifest.xml`: the service, POST_NOTIFICATIONS, and the default channel meta-data;
  - `MainActivity`: read the push extras from the launch intent and from `onNewIntent`;
  - `MainScreen`: observe `PushNavigation`;
  - logout: send `PushRegistration.deviceToken`;
  - sign-in success: `PushSync.registerCurrentToken()` and a permission request;
  - the stage 1 orders screens: refresh through the existing `OrderUpdates` when an ORDER push arrives in the foreground.
- Test: `commonTest/.../push/{PushPayloadTest,PushPolicyTest,PushNavigationTest}.kt`.

**Interfaces:**
- **Events:**
  - `sealed interface PushEvent` with `ChatPush(senderId: Long, senderName: String?, conversationId: Long?, messageId: Long?)` and `OrderPush(orderId: Long, action: String /* new_order | order_status */, status: String?)`;
  - `PushPayload.parse(data: Map<String, String?>): PushEvent?` uses the backend plan's data keys (`category`, `action`, `sender_id`, `conversation_id`, `order_id`, `status`, ...). Missing or bad ids give null.
- **`PushPolicy.shouldShow(event: PushEvent, openPeerId: Long?): Boolean`** is false only for a `ChatPush` whose `senderId == openPeerId`.
- **`PushNavigation`:**
  - `val pending: MutableStateFlow<NotificationDestination?>`, with `sealed interface NotificationDestination { Chat(userId: Long); IncomingOrders; MyOrders }`;
  - `fun destinationFor(event: PushEvent): NotificationDestination`: `new_order` → `IncomingOrders`, `order_status` → `MyOrders`, chat → `Chat(senderId)`.
- **`MainScreen` consumes `pending`:** for `Chat`, it selects the Home tab and pushes `ChatScreen`; for orders, the Profile tab plus that list. Then it clears `pending`. A destination that arrives before sign-in waits until signed in.
- **`MarktMessagingService`:**
  - `onMessageReceived`: parse, then if `shouldShow`, post through `AndroidNotifications` with channels `chat` ("Messages") and `orders` ("Orders"). The PendingIntent opens `MainActivity` with the data as extras. A foreground ORDER push also calls `OrderUpdates`.
  - `onNewToken`: `PushSync.onNewToken`.
- **`PushSync`:**
  - stores the token in `PushRegistration.deviceToken`;
  - sends `registerDevice(token, "android")` only when signed in;
  - is best-effort.
- **Firebase guard:** when `FirebaseApp.getApps(context).isEmpty()` (no `google-services.json`), push setup is skipped. It logs "Push disabled: google-services.json missing" once, and nothing crashes.

- [ ] **Step 1: Write failing tests:**
  - `PushPayloadTest.parsesChatAndOrder`.
  - `PushPayloadTest.badIdsGiveNull`.
  - `notificationSuppressedForOpenChat` (Review Focus 5): `shouldShow(ChatPush(senderId = 5), 5)` is false; with `openPeerId` 6 it is true; an `OrderPush` is always true.
  - `tapDestinationFromPushData` (Review Focus 5): chat data gives `Chat(5)`, `new_order` gives `IncomingOrders`, and `order_status` gives `MyOrders`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** every test: `./gradlew :composeApp:testDebugUnitTest :composeApp:assembleDebug`. Expected: PASS and BUILD SUCCESSFUL, **without** a `google-services.json`.
- [ ] **Step 5: End-to-end on the emulator** (backend running with `bootRun`, no FCM credentials, so the backend logs pushes):
  - as buyer, register; the device registration call happens only if Firebase is configured, otherwise the log line says push is disabled;
  - chat with the seller through curl: live messages, typing (send a typing frame from the IT helper or skip), read ticks;
  - media messages;
  - stories;
  - put the app in the background, send as the seller, and the backend log shows a CHAT push attempt only when the buyer has a registered device;
  - check out an order, and the seller push is logged;
  - `adb logcat -b crash` stays empty.
  
  Take screenshots of the conversations list, a chat with each media type, and the story viewer.
- [ ] **Step 6: Commit** `git commit -m "compose-app: push notifications"`

**Owner actions before push can be checked for real:** there is no code step for these.
- **In Firebase console project `marketinhome-99d25`:**
  - add an Android app with package `com.doubleclick.marktinhome.compose`;
  - download its `google-services.json` into `compose-app/composeApp/` (git-ignored).
- **For the backend:** download a service-account JSON (Project settings → Service accounts), keep it outside the repo, and start the backend with `APP_FCM_CREDENTIALS_FILE=<path>`.
