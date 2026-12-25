# Stage 3 Backend (groups) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the social "groups" area to the backend: groups, posts with images or a video, reactions on posts, comments with one level of replies, and likes on comments.

**Architecture:** One new feature package, `group`, in the stage 1 layout (entities, repositories, services, controllers, `dto/` records). Every table already exists from migration V1. Everything is plain REST behind the existing bearer-token auth. Nothing here uses the WebSocket or push.

**Tech Stack:** unchanged from stage 2 (Spring Boot 4.2.1, Java 17, JPA, Flyway, embedded PostgreSQL for dev and tests).

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md`, sections 6.5, 7.3 and 7.4. Earlier contracts and rulings: `docs/superpowers/plans/2026-12-25-stage1-backend.md`, `docs/superpowers/plans/2026-12-25-stage2-backend.md`, `docs/superpowers/stage1-followups.md`, `docs/superpowers/stage2-followups.md`. The app plan `docs/superpowers/plans/2026-12-26-stage3-compose-app.md` consumes the contract defined here.

## Global Constraints

- **Stage 1 and 2 rules still bind:**
  - the response envelope, with every success HTTP 200;
  - errors 401/403/404/409/422, and a 422 carries `data.errors`;
  - paged lists with snake_case `meta` (`page` 1-based, `perPage` default 20, max 50);
  - camelCase DTO records, with explicit JSON `null` for absent optional values;
  - timestamps through `common/Timestamps`;
  - Java 17, no Lombok, package root `com.doubleclick.marktinhome`;
  - no N+1 queries on any list: counts and "mine" flags for a page are loaded in a bounded number of queries.
- **Schema:** the tables `groups`, `posts`, `post_media`, `post_reactions`, `post_comments` and `comment_likes` exist in V1. Never edit V1–V3. A needed change goes in `V4__...`.
- **Visibility (spec non-goal: no membership):** every signed-in user sees every group and may post, react and comment in it. Every endpoint in this plan needs a signed-in user.
- **Ownership (spec 7.4):**
  - only a group's owner edits the group;
  - only a post's author edits the post;
  - a post is deleted by its author or by the group's owner;
  - a comment is deleted by its author, by the post's author, or by the group's owner.
  - A caller without the right gets **403** with a readable message, because groups are public and hiding their existence serves nothing.
- **Reactions are exactly** `LIKE`, `LOVE`, `HAHA`, `WOW`, `SAD`, `ANGRY` (the old app's "Smile" is `HAHA`).
- **Media rules:**
  - a group's `imageUrl` and `coverUrl` must each be the caller's own `image/*` upload (`/files/...` row in `uploads`);
  - a post's media is either 1–10 `IMAGE` items, each the caller's own `image/*` upload, or exactly 1 `VIDEO` item, the caller's own `video/mp4` upload;
  - on an edit, a URL the group or post already holds is accepted unchanged, so imported `http...` URLs survive an edit;
  - a failed check is a 422 on the field, with "Upload the file first.".
- **No pushes and no socket frames** in this stage.
- `backend/` is its own build. This plan never touches `app/` or `compose-app/`.
- **Process:** never run two Gradle builds at once, and never run `./gradlew --stop` (it stops every Gradle daemon on the PC). A backend may already be running on port 8080 from a standalone jar; never stop it or the postgres on port 54329. Tests use their own embedded postgres on a random port.

## Review Focus

1. **Tapping a reaction twice quickly, or from two devices at once,** leaves one reaction row for that user and a correct count; it never returns 500 from the primary key. Test: Task 2 `concurrentReactionsKeepOneRow`.
2. **Someone who isn't the owner or author** can't change a group, post or comment: 403, and nothing changes. Tests: Task 1 `onlyOwnerEditsGroup`; Task 2 `onlyAuthorEditsPost`, `authorOrGroupOwnerDeletesPost`; Task 3 `commentDeleteRights`.
3. **A reply to a reply, or to a comment on another post,** is refused with 422, never stored as a second level. Test: Task 3 `replyOnlyToTopLevelCommentOfSamePost`.
4. **Deleting a post** removes its media rows, reactions, comments, replies and comment likes, and the group's post count follows. Test: Task 2 `deletingPostRemovesEverythingUnderIt`.
5. **An old shared link** still opens its group: `GET groups/{id}` accepts the old Firebase key as well as the numeric id. Test: Task 1 `groupByLegacyId`.

---

## File structure

```
backend/src/main/java/com/doubleclick/marktinhome/group/
├── Group, Post, PostMedia, PostMediaType, PostReaction, ReactionType, PostComment, CommentLike (+ repositories)
├── GroupService, GroupController
├── PostService, PostController, ReactionService
├── CommentService, CommentController
├── GroupMedia (the shared upload-ownership check)
└── dto/*
backend/src/main/java/com/doubleclick/marktinhome/dev/DevGroupSeeder.java
backend/src/test/java/.../group/{GroupIT, PostIT, PostCommentIT}.java
```

---

### Task 1: Groups

**Files:**
- Create: `group/{Group,GroupRepository,GroupService,GroupController,GroupMedia}.java`, `group/dto/{GroupSummaryDto,GroupDto,GroupRequest}.java`.
- Modify: `support/TestData.java` (a `group(owner, name)` builder).
- Test: `group/GroupIT.java`.

**Interfaces:**
- **DTOs:**
  - `GroupSummaryDto(long id, String name, String imageUrl, int postCount)`;
  - `GroupDto(long id, String name, String details, String imageUrl, String coverUrl, UserRef owner, String createdAt, int postCount, boolean isOwner, String shareUrl /* "marktinhome://group/{id}" */)`;
  - `GroupRequest(@NotBlank @Size(max=100) String name, @NotBlank @Size(max=2000) String details, @Size(max=1024) String imageUrl, @Size(max=1024) String coverUrl)`.
- **Endpoints:**
  - `GET groups?query=&page&perPage`: paged `GroupSummaryDto`, newest group first.
    - `query` matches the name with a case-insensitive `ILIKE`, with `%` and `_` escaped.
    - `postCount` for the page comes from one grouped query.
  - `POST groups`, body `GroupRequest`: returns `GroupDto`. The caller becomes the owner. Images are optional; when present they follow the media rules.
  - `GET groups/{id}`: `GroupDto`. An all-digits `{id}` is looked up by id, anything else by `legacy_id`. Missing → 404 "Group not found.".
  - `PUT groups/{id}`, body `GroupRequest`: returns `GroupDto`. It replaces name, details and both image URLs (a null URL clears that image). A non-owner gets 403 "Only the group's owner can change it.".
- `GroupMedia.requireOwnImage(String url, long userId, String field, String currentUrl)`: passes when `url` is null, equals `currentUrl`, or is the user's own `image/*` upload; otherwise it throws the 422 from the Global Constraints. Task 2 adds the post variant next to it.

- [ ] **Step 1: Write failing tests in `GroupIT`** (extends `ApiTestBase`):
  - `createThenReadGroup`: A creates "Cairo Sellers" with details → `$.data.owner.id == A`, `isOwner == true`, `postCount == 0`, `shareUrl == "marktinhome://group/<id>"`; B reads it → `isOwner == false`.
  - `listIsNewestFirstAndSearchable`: groups "Alpha" then "Beta" → the list is Beta, Alpha; `?query=alp` → only Alpha; `?query=%25` (a literal `%`) → empty.
  - `onlyOwnerEditsGroup` (Review Focus 2): B's `PUT` → 403, `$.message == "Only the group's owner can change it."`, and the name is unchanged; A's `PUT` → the new name.
  - `groupImagesMustBeOwnUploads`: A's group with B's upload URL as `imageUrl` → 422 on `imageUrl`; an own PDF upload → 422; an own PNG → 200.
  - `editKeepsAnExistingLegacyImageUrl`: a group whose `image_url` is `https://firebasestorage.example/x.jpg` (set with JDBC) → a `PUT` sending the same URL back → 200 and the URL is unchanged.
  - `groupByLegacyId` (Review Focus 5): a group with `legacy_id = "uid123:1650000000000"` → `GET groups/uid123:1650000000000` returns the same `$.data.id` as the numeric lookup.
  - `blankNameIs422`, `unknownGroupIs404`, `groupsNeedAuth` (no token → 401).
- [ ] **Step 2: Run** `cd backend && ./gradlew test --tests '*GroupIT'`. Expected: FAIL (classes missing).
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test`. Expected: every test passes (164 before this plan, plus the new ones).
- [ ] **Step 5: Commit** `git commit -m "backend: groups"`

---

### Task 2: Posts and reactions

**Files:**
- Create: `group/{Post,PostMedia,PostMediaType,PostReaction,ReactionType}.java` and their repositories, `group/{PostService,PostController,ReactionService}.java`, `group/dto/{PostDto,PostMediaDto,PostRequest,ReactionRequest,ReactionSummaryDto}.java`.
- Modify: `group/GroupMedia.java` (the post media check), `group/GroupService.java` only if `postCount` needs it, `support/TestData.java`.
- Test: `group/PostIT.java`.

**Interfaces:**
- **DTOs:**
  - `PostMediaDto(String url, String type /* IMAGE | VIDEO */)`;
  - `PostDto(long id, long groupId, UserRef author, String body, List<PostMediaDto> media /* by position */, String createdAt, String updatedAt, boolean edited, int reactionCount, String myReaction, int commentCount /* comments + replies */, boolean canEdit, boolean canDelete, String shareUrl /* "marktinhome://group/{groupId}/post/{id}" */)`;
  - `PostRequest(@Size(max=5000) String body, @Valid @Size(max=10) List<PostMediaDto> media)`;
  - `ReactionRequest(@NotNull ReactionType reaction)`;
  - `ReactionSummaryDto(int reactionCount, String myReaction)`.
- **Content rule:** a post needs a non-blank `body` or at least one media item (422 on `body`: "Write something or add a photo or video."). A text-only post is allowed; the old app could not do this. Media follows the Global Constraints: 1–10 images, or exactly 1 video, never mixed (422 on `media`).
- **Endpoints:**
  - `GET groups/{id}/posts?page&perPage`: paged `PostDto`, newest first (`created_at DESC, id DESC`). Media, reaction counts, the caller's reactions and comment counts for the page are loaded in a bounded number of queries.
  - `POST groups/{id}/posts`, body `PostRequest`: returns `PostDto`. Any signed-in user may post.
  - `GET posts/{id}`: `PostDto`, or 404 "Post not found.".
  - `PUT posts/{id}`, body `PostRequest`: returns `PostDto`. Author only, else 403 "Only the author can change this post.". It replaces the body and the media list; a URL the post already holds is accepted. It sets `updated_at`, and `edited` is true from then on.
  - `DELETE posts/{id}`: `data: null`. The author or the group's owner, else 403 "You can't delete this post.".
  - `PUT posts/{id}/reaction`, body `ReactionRequest`: returns `ReactionSummaryDto`. An upsert (`INSERT ... ON CONFLICT (post_id, user_id) DO UPDATE`).
  - `DELETE posts/{id}/reaction`: returns `ReactionSummaryDto`. Idempotent.
- `canEdit` = caller is the author. `canDelete` = caller is the author or the group's owner.

- [ ] **Step 1: Write failing tests in `PostIT`:**
  - `textOnlyPost`: body "Hello" with no media → 200, `media` is empty, `edited == false`, `reactionCount == 0`, `myReaction` is null, `commentCount == 0`.
  - `imagesPostKeepsOrder`: 3 own image uploads → `media[0..2].url` in the order sent, each `type == "IMAGE"`.
  - `videoPostTakesExactlyOne`: 1 own `video/mp4` upload → 200; a video plus an image → 422 on `media`; 2 videos → 422; 11 images → 422.
  - `emptyPostIs422`: no body, no media → 422 on `body`.
  - `foreignOrWrongTypeMediaIs422`: another user's image URL → 422 on `media`; an own PDF sent as IMAGE → 422.
  - `feedIsNewestFirstAndPaged`: 25 posts → `perPage=10&page=3` gives 5 rows, `meta.total == 25`, the first page starts with the newest.
  - `onlyAuthorEditsPost` (Review Focus 2): B's `PUT` → 403; the author's `PUT` with a new body and one kept image → `edited == true`, the body changed, the kept URL accepted.
  - `authorOrGroupOwnerDeletesPost` (Review Focus 2): C (neither) → 403; the group's owner deletes B's post → 200; `GET posts/{id}` → 404.
  - `reactionUpsertsAndCounts`: A reacts LIKE, B reacts LOVE → `reactionCount == 2`; A changes to WOW → still 2, A's `myReaction == "WOW"`; A deletes → 1, `myReaction` null; deleting again → still 200.
  - `concurrentReactionsKeepOneRow` (Review Focus 1): 8 parallel `PUT reaction` calls from one user with mixed reactions → every response is 200 and exactly 1 row exists for that user.
  - `unknownReactionIs422`.
  - `deletingPostRemovesEverythingUnderIt` (Review Focus 4): a post with 2 images, 2 reactions, a comment, a reply and a comment like (rows inserted with JDBC, since Task 3's endpoints don't exist yet) → after `DELETE`, zero rows remain in `post_media`, `post_reactions`, `post_comments` and `comment_likes` for it, and the group's `postCount` dropped by 1.
  - `feedQueryCountDoesNotGrow`: the statement count for the feed is the same with 2 posts and with 8 (follow `ChatIT.conversationListQueryCountDoesNotGrow`, including its wait for the executors).
- [ ] **Step 2: Run** `./gradlew test --tests '*PostIT'`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew test`. Expected: all PASS.
- [ ] **Step 5: Commit** `git commit -m "backend: group posts and reactions"`

---

### Task 3: Comments, replies, comment likes, and dev seed data

**Files:**
- Create: `group/{PostComment,PostCommentRepository,CommentLike,CommentLikeRepository,CommentService,CommentController}.java`, `group/dto/{PostCommentDto,PostCommentRequest,CommentLikeDto}.java`, `dev/DevGroupSeeder.java`.
- Test: `group/PostCommentIT.java`.

**Interfaces:**
- **DTOs:**
  - `PostCommentDto(long id, long postId, Long parentCommentId, UserRef user, String body, String createdAt, int likeCount, boolean likedByMe, int replyCount /* 0 for a reply */, boolean canDelete)`;
  - `PostCommentRequest(@NotBlank @Size(max=2000) String body, Long parentCommentId)`;
  - `CommentLikeDto(int likeCount, boolean likedByMe)`.
- **Endpoints:**
  - `GET posts/{id}/comments?page&perPage`: paged top-level comments, oldest first (`created_at, id`), each with its `replyCount`, `likeCount` and `likedByMe`, loaded in a bounded number of queries.
  - `GET comments/{id}/replies?page&perPage`: paged replies of a top-level comment, oldest first. A reply id or an unknown id → 404 "Comment not found.".
  - `POST posts/{id}/comments`, body `PostCommentRequest`: returns `PostCommentDto`.
    - With `parentCommentId`, the parent must be a top-level comment of the same post; otherwise 422 on `parentCommentId`: "You can only reply to a comment on this post.".
  - `DELETE comments/{id}`: `data: null`. Allowed for the comment's author, the post's author, or the group's owner; otherwise 403 "You can't delete this comment.". Deleting a comment removes its replies and likes (the foreign keys cascade).
  - `PUT comments/{id}/like` and `DELETE comments/{id}/like`: return `CommentLikeDto`. Both are idempotent (`INSERT ... ON CONFLICT DO NOTHING`). Comments and replies can both be liked.
- `PostDto.commentCount` (Task 2) now reflects real comments plus replies.
- **`DevGroupSeeder`** (`@Profile("dev")`, an `ApplicationRunner` ordered after `DevDataSeeder`, and it runs only when `groups` is empty and the seeded seller exists): 2 groups ("Cairo Sellers", owned by the seller; "Deals and Finds", owned by the admin), each with a picsum image and cover (`https://picsum.photos/seed/mihg{n}/...`), 3 posts each (one text-only, one with 3 picsum images, one more text with an image), 2 comments and a reply on the first post, and a few reactions. It logs one line with the counts.

- [ ] **Step 1: Write failing tests in `PostCommentIT`:**
  - `commentsOldestFirstWithCounts`: two comments, the first with 2 replies and 1 like by the caller → `data[0]` is the first comment, `replyCount == 2`, `likeCount == 1`, `likedByMe == true`; `data[1].replyCount == 0`.
  - `repliesListedOldestFirst`: `GET comments/{id}/replies` → 2 rows in order, each with `parentCommentId` set and `replyCount == 0`.
  - `replyOnlyToTopLevelCommentOfSamePost` (Review Focus 3): a reply whose parent is a reply → 422 on `parentCommentId`; a parent from another post → 422; a valid parent → 200.
  - `commentDeleteRights` (Review Focus 2): a stranger → 403; the comment's author → 200; the post's author deletes someone else's comment → 200; the group's owner deletes a comment on someone else's post → 200.
  - `deletingCommentRemovesRepliesAndLikes`: after the delete, the replies and the likes are gone, and the post's `commentCount` dropped by 1 + the reply count.
  - `likeIsIdempotent`: `PUT like` twice → `likeCount == 1`; `DELETE` twice → 0; a reply can be liked.
  - `postCommentCountIncludesReplies`: 2 comments + 3 replies → `GET posts/{id}` shows `commentCount == 5`.
  - `blankCommentIs422`, `unknownPostIs404`.
  - `commentListQueryCountDoesNotGrow`: the statement count is the same with 2 comments and with 8.
- [ ] **Step 2: Run** `./gradlew test --tests '*PostCommentIT'`. Expected: FAIL.
- [ ] **Step 3: Implement**, including the seeder.
- [ ] **Step 4: Run** `./gradlew test --rerun-tasks`. Expected: every test in the project passes.
- [ ] **Step 5: Smoke check without disturbing the running backend:** start this build on another port with a throwaway database, `./gradlew bootRun --args='--server.port=8090 --app.embedded-db.port=54340 --app.embedded-db.data-dir=build/smoke-pg'`. Log in as `seller@marktinhome.local` / `password123` with curl against port 8090, and check `GET /api/v1/groups` lists the 2 seeded groups and `GET /api/v1/groups/{id}/posts` lists 3 posts. Stop that process (only that one) and delete `build/smoke-pg`.
- [ ] **Step 6: Commit** `git commit -m "backend: post comments, replies, comment likes, dev group seed"`
