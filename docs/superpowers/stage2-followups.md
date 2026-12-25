# Stage 2 — decisions made during the build, and follow-ups

Branch `rebuild/stage-2`, stacked on `rebuild/stage-1`. Plans: `docs/superpowers/plans/2026-12-25-stage2-backend.md` and `docs/superpowers/plans/2026-12-25-stage2-compose-app.md`.
Every task was built by a subagent, reviewed, and fixed where needed. Each part then got a whole-branch review and one fix wave.

## Backend (done: commits b0b2402..9c36028, 160 tests passing)

### Rulings (decisions taken on the owner's behalf; rework any that are wrong)
1. **Test base class.** Task 1 was allowed to modify `support/ApiTestBase.java` to clear the fake push sender. Cost if wrong: none.
2. **Bulk updates clear the persistence context.** `markDeleted` and `touch` got `@Modifying(clearAutomatically = true)`, so a live "deleted" update can never carry the deleted text or media. Cost if wrong: one extra reload.
3. **A reused `clientId` returns the existing message**, even when it was first used in a different conversation. This is what the plan says. Client ids are random per send, and the returned message is always the caller's own. Cost if wrong: an odd case in the app's pending-bubble handling.
4. **Live frames run on their own single worker thread (`socketExecutor`), not synchronously on the request thread as the plan said.** The design only requires "after commit". The synchronous version held two database connections per chat request and could freeze the server under load. Cost if wrong: frames arrive a few milliseconds later.
5. **Dead-phone detection is a custom sweep, not the server's built-in idle timeout.**
   - Every connection is pinged every 25 s (`app.ws.ping-interval`).
   - A connection that has sent nothing, not even a pong, for 70 s (`app.ws.idle-timeout`) is dropped, and the user is shown offline.
   - The built-in timeout would never fire, because the pings themselves count as activity.
   - Cost if wrong: none known.
6. **Live online status reaches only people who already share a conversation with that user.** A brand-new chat shows the online dot from the moment the screen loaded, until the first message. This is parked: the app re-reads the other user when the connection comes back. Cost if wrong: a stale online dot on a new chat.
7. **Every sent message also sends a small `read` update for the sender.** Replying means you have read the conversation up to your reply; the reviewer confirmed this matches the stored state. Cost if wrong: one small extra frame per message.
8. **A slow phone gets at most 3 s per live update** (`app.ws.send-timeout`) before its connection is dropped and it reconnects. Before, one stalled phone could delay everyone's live updates for up to 20 s. Cost if wrong: more reconnects on very bad networks.

### Decisions from the plan, as built (already shown to the owner with the plan)
- Stories are visible to you and to people you share a conversation with, not to everyone.
- A chat push is sent only when the recipient has no open live connection.
- File messages are PDF only.
- Messages are sent over REST only; the live connection carries deliveries, typing, read and online updates.
- Message history uses id cursors (`before` / `after`), not page numbers.

### Final review: fixed in the fix wave (9c36028)
- A password reset now deletes all of that account's phone registrations, so a signed-out or lost phone stops receiving notifications.
- FCM failures are logged by error code, with no tokens or text. A wrong-project token (`SENDER_ID_MISMATCH`) is removed.
- A server restart no longer leaves a stale "last seen".
- A reply publishes a read update.
- Added tests: the FCM credentials check at startup, and a logout test that asserts a 401.

### Owner actions
- **For real push:** download a Firebase service-account JSON (project `marketinhome-99d25`), keep it outside the repo, and start the backend with `APP_FCM_CREDENTIALS_FILE=<path>`. Without it the backend only logs pushes.
- **Before any deployment** (still open from stage 1): rate limiting, the admin-on-register fix, and an allowed-origins decision for `/ws`. Today any origin is allowed; that is safe only because auth is a bearer token.

### The reviewer declined to judge these (your call)
- User search matches emails, so a signed-in user can check whether an email is registered.
- Every signed-in user can see anyone's online status and "last seen".
- `/files/**` is public, so media from a deleted message or story stays reachable by its URL (stage 1 storage design).
- One open connection on any device suppresses pushes to all of that user's devices.
- The server assumes a single instance: the live-connection registry, the online status and the typing throttle are all in memory.
- There is no user blocking and no rate limiting on chat.

### Deferred minor items (none blocks stage 2)
- **Push:**
  - a payload-level `INVALID_ARGUMENT` would delete every recipient token;
  - dead tokens collected from earlier 500-token chunks are lost if a later chunk throws;
  - `AuthController` depends directly on `DeviceTokenRepository`;
  - there is no test for a real checkout rollback;
  - `FcmPushSenderTest.allDeliveredLogsNoWarning` asserts on "FCM" in captured output, which another thread's log could trip;
  - the WARN line says "dead tokens removed", but `PushService` does the removing;
  - PushIT uses `assertTrue(!x)`.
- **Chat REST:**
  - id-order cursors can skip a message that commits late (the live connection covers it);
  - test gaps: `_` escaping in search, a successful VIDEO send, `after=` beyond 200, a deleted last message in the list;
  - V1's `idx_conversations_user_b` is redundant after V3;
  - the user search is raw SQL inside `ChatService`;
  - `GET users/{id}` also returns the caller;
  - `MessagePreview` uses `JsonMapper.shared()`;
  - SpringDoc WARN noise in test output.
- **Live connection:**
  - open connections outlive token expiry, which is checked only at the handshake;
  - typing can be sent to any user id, and there is no per-connection rate limit;
  - there is no startup check that the idle timeout is at least twice the ping interval;
  - tight timing margins in two tests;
  - the reset-password test adds one more Spring test context;
  - closing a connection on revoke runs on the request thread;
  - there is no test for the 8 KB frame limit;
  - a parsing test sits in `TypingThrottleTest`.
- **Stories:**
  - no tie-breaker when two users' newest stories have the same timestamp;
  - no wiring test for the scheduled cleanup;
  - deleting a story leaves its upload row and file.

## Backend additions after the app was built (commit d91e1a5, 164 tests passing)

The owner asked for the ECC pack (github.com/affaan-m/ecc) to be used. The owner chose "review checklists only": nothing from it is installed, and its Spring Boot security and verification checklists were applied as a read-only review of the backend. Result: no critical finding; every section passed except rate limiting (already known) and logging.

Fixed in the final fix wave:
- The password-reset code logger now exists only in the `dev` and `test` profiles. Any other profile fails at startup with "No reset-code sender is configured for this profile." until a real sender is added.
- Push failure logs carry the exception class only.
- `POST auth/logout` revokes the token whatever the request body or content type is.

Added to the "before any deployment" list (not changed):
- Swagger UI and `/v3/api-docs` are public in every profile.
- Sign-in tokens never hard-expire: each use slides the 90-day window, and "sign out everywhere" exists only through a password reset.
- `embedded-postgres` ships in the production jar.
- An avatar `imageUrl` may be any http(s) URL, so a user could track who views their profile.
- There is no size cap on JSON request bodies, and no dependency vulnerability scan.
- `forgot-password` can be called again without limit, so a 6-digit code can still be brute-forced by cycling codes. This makes rate limiting on both `forgot-password` and `reset-password` a hard gate.
- Registration's "already registered" error reveals which emails have accounts.
- A device token moves to whoever registers it (accepted design; FCM tokens are hard to obtain).
- The logout body is read with no size limit.

**Owner decision still open:** the local backend listens on every network interface, and the seeded admin account has a known password (`password123`). Anyone on the same Wi-Fi could reach it if Windows Firewall allows Java. Binding it to this PC only (`server.address: 127.0.0.1` in `application-dev.yml`) keeps the emulator and USB phones working, but stops access over Wi-Fi by IP address.

## App (done: commits ee5e7a9..8a8267c, 306 tests passing)

Six tasks: the chat data layer and live connection; the chat list, people search and entry points; the chat screen; media messages; stories; push notifications. Then a whole-app review and one fix wave. The app is Kotlin Compose Multiplatform, built on the owner's eslam-skill patterns (stage 1 code and ResturantKMP were the reference for every task and every review).

### Rulings (decisions taken on the owner's behalf; rework any that are wrong)
1. **Pending sends keep the full request** (client id, type, text, media URL, reply target), so Retry after a failed send never uploads the file again. Cost if wrong: rework of the pending model.
2. **Location messages use 6 fixed decimals** ("30.050000,31.230000"), not the plan's "30.05,31.23". The backend rejects exponents and long decimals. Cost if wrong: one test string.
3. **Nothing is shown from a push while signed out**, and the manifest names a default notification icon and color, because Android shows background notifications without running the app. Cost if wrong: one extra parameter.
4. **After a reconnect, the chat fetches missed messages in up to 5 pages.** If more were missed, the list is replaced with the newest page and older ones load on scroll. Cost if wrong: none.
5. **After a reconnect, the chat also reloads the newest page and the other user**, to catch deletions and online status missed while disconnected. Cost if wrong: one extra request per reconnect.
6. **The live connection follows the app's lifecycle through the Compose Multiplatform lifecycle API**, in shared code. Cost if wrong: small.
7. **The owner's phones:** the Realme and the Samsung may be driven for tests, but the photo, video, file and contact pickers and the microphone are never opened on them by automation. Media flows were checked on the emulator only. Cost if wrong: less device coverage for media.
8. **A background reload of the chat list that fails shows no error**; only the user's own pull-to-refresh reports a failure. Cost if wrong: stale rows with no hint until the next update.
9. **The "+" stays on "Your story" when a story already exists**, so a second story can be added (the plan said "+" only when you have none). The "+" is a small target next to the avatar, so a mis-tap can start an add. Cost if wrong: a one-line change.
10. **Navigation restore was promoted from a stage 1 leftover to a must-fix**, because full-screen pickers make Android recreate the app's screen more often.
11. **Screens that can be open twice each get their own identity** (a stored unique key), and a chat is found by its user id. The simpler option, making Profile's "Messages" row switch tabs, was not taken, because stage 1's product screens had the same hidden problem. Cost if wrong: a chat is found by scanning the stack.
12. **A send, with its upload, carries on when the chat is left.** There is no queue that survives the app being killed. Cost if wrong: a message is still lost if Android kills the app mid-send.
13. **ECC use (owner's choice):** review checklists only. Its Kotlin coroutines, Kotlin testing and security-review checklists were lenses in the final review. Its `android-clean-architecture` and `compose-multiplatform-patterns` skills were not applied, because they conflict with eslam-skill. Where a checklist preferred other tools (Turbine, MockK, AndroidX ViewModel, Compose Navigation), the project's own patterns won.
14. **No second fix wave.** What the re-check of the fix wave still found is listed under "Still open" below.

### What the final fix wave fixed (285901d)
- After a picker or any screen recreation, the app comes back to the same screen with the right tab highlighted. The Home tab now returns to its first screen only on a real tab switch.
- The same screen open in two tabs no longer shares one ViewModel, so closing one copy no longer kills the other (10 screens).
- A message sent just before leaving the chat, or a media upload in progress, still goes out.
- Chat bubbles always show the time; "last seen" shows date and time for earlier days; product comment dates are in local time.
- Uploads get 10 minutes instead of 60 seconds.
- Starting a voice recording or opening the contact or PDF picker can no longer crash the app.
- A failed "mark as read" is retried; the input is disabled while the chat failed to load.
- A playing voice note pauses when recording starts, and all playback pauses when the app goes to the background.
- The reconnect loop survives an engine-side cancellation, and backs off when the server keeps dropping the connection.
- Stories viewer: the delete dialog deletes the story it asked about; Close can't pop twice; no skipped story during a delete.
- Notification taps: a malformed intent can't crash the app; reopening from Recents doesn't replay a tap; background notifications hide message text on the lock screen (new installs).
- Accessibility: the Home messages button and the avatar letter are read correctly.

### Fixed after the fix wave, at the owner's request (8a8267c)
- **`MyOrdersScreen` could be open twice** (from "View my orders" after checkout in the Cart tab, and from Profile) and was missed by the unique-key fix, so closing one copy left the other dead. Both orders lists now have their own key, and a notification tap still reuses an orders list that is already open. Checked on the Realme: after closing the checkout copy, the Profile copy refreshed and showed the new order.

Final verification on 8a8267c, run by the controller with `--rerun-tasks`: app 306 tests, 0 failures; backend 164 tests, 0 failures.

### Still open after the fix wave
- **Minor: "back to Home" is inconsistent.** The drawer and the empty cart's "back to home" button switch to Home without resetting it, so the category list or Home opens on top of whatever Home was left on. A notification tap also opens on top of the current Home stack; that one is intended.
- Minor: a send could in theory be cancelled before it starts (a one-frame window); a send that fails after the chat was left fails silently; the 30-second "stable connection" rule in the reconnect logic has no test; `ChatSocketTest` doesn't close its test clients.
- Minor: the lock-screen setting reaches existing installs only after a reinstall.

### Owner actions
- **For real push notifications:** in Firebase project `marketinhome-99d25`, add an Android app with package `com.doubleclick.marktinhome.compose`, and put its `google-services.json` in `compose-app/composeApp/` (git-ignored). Until then the app builds and runs, and logs "Push disabled: google-services.json missing". Firebase messaging is on BOM 34.19.0, because BOM 35 needs Android 7 and the app supports Android 6.
- **Not yet checked on a device:** real pushes (need Firebase), and registering/unregistering the phone for pushes (unit-tested only).
- **Before any release** (in addition to stage 1's list): debug logging prints message text to logcat (`DEBUGMODE = true` in every build); `allowBackup` includes the sign-in token; cleartext `http`/`ws` must become `https`/`wss`; voice notes can't be recorded with a screen reader.

### Device test record (the owner's phones; automation tapped only inside the new app)
- **Realme RMX1921 (Android 11) as buyer, Samsung SM-A556E as seller,** connected to the local backend over `adb reverse`.
- Order flow: the buyer placed order #107, the seller accepted it, the buyer saw "Accepted".
- Shopping extras: search, favorite, rating, comment.
- Chat list: live online status between the two phones, a live new message, unread badges matching the server, people search.
- Chat screen: history with read ticks, "typing…" in both directions, live delivery, reply with a quote, delete for everyone.
- Full build on the Realme: starts without Firebase, stories row, attach sheet, simulated notification taps (chat and order, warm and cold start).
- Fixed build on the Realme: chat times, a message sent then left, the same list open in two tabs, the logout fix.
- Not tested on the phones: sending media and adding a story (pickers), real pushes. The Samsung dropped off wireless debugging before the last two rounds.

### Things that happened during the build
- **The backend went down twice.** First the system stopped it because the PC ran critically low on memory. Then a cleanup command I had told a builder to run (`gradlew --stop`) stopped its process. It now runs as a standalone jar, which builds can't stop.
- **Test data left in the local dev database:** extra conversations from tests ("Fix Wave", "Admin", `media-a`/`media-b@test.local`), orders #108 and #109 (pending, to Seller), and one unrevoked test sign-in token for the seller. Deleting `backend/data/pg` resets the whole dev database.
- **The Samsung asked to save the test login in Samsung Pass;** it was declined (Cancel).
- **The Realme's clock runs one hour ahead** of real Cairo time, so times in the app look one hour behind the phone's clock. The app's conversion is right.

### Deferred minor items (none blocks stage 2)
- **Live connection:** the 401 check depends on Ktor's error wording; the token is read twice at connect; copied leftovers in the socket client; the "disconnected" event can be dropped (screens rely on the connected flag); the token-flow listener leaks one listener per logout.
- **Chat list:** the Home badge drops to 0 and back on each Home entry (same as the cart badge); "Message seller" is absent from the product skeleton; "99+" is a literal in two places; every live update during a reload restarts the reload; untested: a second new failure, a row with no last message, a load-more racing a live update.
- **Chat screen:** a delete that arrives before its message can be lost if a stale page brings the message back; the typing-throttle test doesn't pin the 3-second boundary; no tests for ignoring another conversation's message or for a failed delete; the first load and an early reconnect both fetch the newest page; the iOS clipboard code is uncompiled.
- **Media:** bytes of failed uploads are kept until the chat is closed; reading a large file makes extra copies in memory; video thumbnails download the whole video; the voice bubble shows no length before playing; a failed voice playback shows nothing; slide-to-cancel ignores right-to-left layouts; chat photos upload as "avatar.jpg"; small code nits.
- **Stories:** a story that expires while being viewed isn't removed; the timer starts before the image loads; two snackbars can overlap on the Messages screen; the stories row is hidden when the list fails to load, and a failed row load is silent; your avatar on "Your story" is read once.
- **Push:** a tap that arrives while signed out can open after a different account signs in (navigation only); notification request codes use a hash (collision is negligible); one push test uses a real dispatcher.
- **Stage 1 leftovers still open:** the order details screen shows a stale status after a restore (no get-by-id endpoint); four separate date helpers could be merged.
