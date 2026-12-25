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

## App

Filled in when the app plan finishes.
