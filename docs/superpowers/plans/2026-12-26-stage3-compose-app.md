# Stage 3 Compose App (groups) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the "Coming soon" Groups tab with the real social area: the groups list, creating a group in three steps, the group page with its posts, creating and editing posts with photos or a video, reactions, and the post page with comments, replies and comment likes.

**Architecture:** Same layers as stages 1 and 2, in the developer's own style: `GroupApiService` → `GroupRepo`/`GroupRepoImpl` → `GroupUseCase` → `BaseViewModel` → Screen, with paged lists on the existing `Pager`. Everything is plain REST; nothing here uses the live connection. Media reuses the stage 2 upload chain, viewers and pickers, plus one new multi-photo picker behind `expect`/`actual`.

**Tech Stack:** unchanged from stage 2 (Kotlin 2.5.0, Compose Multiplatform 1.11.1, Voyager, Koin, Ktor 3.6.3, Coil 3.4.0, Glint 0.1.2, media3 1.11.2).

**Spec:** `docs/superpowers/specs/2026-12-25-marktinhome-rebuild-design.md`, sections 8, 8.3 and 8.4. **API contract:** `docs/superpowers/plans/2026-12-26-stage3-backend.md` (every endpoint and DTO used here). Earlier rulings: `docs/superpowers/stage1-followups.md`, `docs/superpowers/stage2-followups.md`.

## Global Constraints

- **eslam-skill binds every task.** The app must read as if the developer wrote it. Before writing each kind of file, open the closest existing file in `compose-app/` (stages 1 and 2) and reproduce its pattern; ResturantKMP (`C:\Users\3pillars\StudioProjects\ResturantKMP`) is the reference behind those.
  - The call chain is `XApiService` → `XRepo`/`XRepoImpl` → `XUseCase` → `BaseViewModel<State, Event>` → Screen.
  - API functions have the shape `suspend fun x(..., response: (RequestState<...>) -> Unit)`, emitting `Loading` first.
  - Each screen has its own `XScreen`/`XState`/`XEvent`/`XViewModel` files, under `ui/user/screens/groups/<area>/`.
  - ViewModels are Koin `factory` entries in the single `appModule`, obtained with `koinScreenModel` (and `parametersOf` for arguments).
  - No new architecture: no MVI library, no new Result or error types, no new navigation.
- **Compose Multiplatform:** shared code in `commonMain`; platform features behind `expect`/`actual`, with an Android actual and an iOS stub. Only Android is built.
- **Rules carried from stage 2's reviews:**
  - every new Voyager screen holds only `java.io.Serializable` params, declares `override val key: ScreenKey = uniqueScreenKey`, and is added to `ScreenSerializationTest`;
  - dates are shown through `formatLocalDateTime` (`core/extension/DateTime.kt`), never by slicing the UTC string;
  - a picker's `launch` is wrapped for `ActivityNotFoundException` and reports its pick-failed message;
  - a network write the user started (create a group, a post, a comment) is not cancelled by leaving the screen: its network part runs in `withContext(NonCancellable)`;
  - an in-flight flag is set before `launch`, so a double tap sends one request;
  - errors are shown only through `getErrorMessage` / `toErrorDisplay`; every string is in `strings.xml`; icons are Feather icons through `AppIcons`;
  - models mirror the backend DTOs field for field, with nullable Kotlin fields for JSON nulls.
- **Media limits (same as chat):** photos are re-encoded to JPEG and are ≤ 10 MB; a video must be `video/mp4` and ≤ 50 MB ("This video format isn't supported." / "The file is too large."); a post has 1–10 photos or exactly 1 video.
- **Reactions** are `LIKE`, `LOVE`, `HAHA`, `WOW`, `SAD`, `ANGRY`, in that order in the picker.
- **Glint (spec 8.3), only in these places:** `AutoSkeleton` on the first load of the groups list and of a group's posts (`isLoading = true` initially, skeleton content not clickable), and `Modifier.pop` on the reaction button when the caller's reaction changes. Nothing else.
- **Out of scope here:** the group QR code and QR scanning (stage 4), opening incoming `marktinhome://` links (stage 5). Sharing a link as text is in scope.
- **Process:**
  - never run two Gradle builds at once, and never run `./gradlew --stop`;
  - install with `adb -s emulator-5554 install -r`, never `installDebug`;
  - the owner's phones (`9ec70f68`, `R5CX73Y3DLV`) are never touched by an implementer, and no picker or microphone is ever opened on them;
  - manual checks use the emulator and the test accounts `media-a@test.local` / `media-b@test.local` (password `password123`), against the backend the controller runs on port 8080 (never stop or restart it).

## Review Focus

1. **Tapping a reaction several times quickly, or a reaction request that fails:** the button shows the new state at once, the last choice wins on the server, and a failure puts the old reaction and count back with a message. Test: Task 3 `reactionIsOptimisticAndRollsBack`, `quickReactionChangesEndOnTheLastOne`.
2. **Creating a post when an upload fails halfway, or tapping Post twice:** nothing is posted until every file is uploaded; Retry doesn't upload finished files again; one tap or two, one post. Tests: Task 3 `failedUploadKeepsThePostBackAndRetryResumes`, `postButtonSendsOnce`.
3. **Something was deleted by someone else while it is on screen** (a post, a comment): the action gets a 404, the item leaves the list with a message, and nothing crashes. Tests: Task 3 `reactingToADeletedPostRemovesIt`; Task 4 `replyingToADeletedCommentRemovesIt`.
4. **A new post or comment arrives while a list is scrolled:** the item I just created appears once, and loading the next page doesn't duplicate rows. Tests: Task 3 `newPostAppearsOnceAndPagingDoesNotDuplicate`; Task 4 `newCommentAppearsOnceAtTheEnd`.
5. **Only the owner or author sees Edit and Delete,** and a 403 from the server (rights changed meanwhile) shows its message instead of failing silently. Tests: Task 2 `editIsOfferedOnlyToTheOwner`; Task 3 `forbiddenDeleteShowsTheServerMessage`.

---

## File structure

```
compose-app/
├── domain/src/commonMain/kotlin/com/doubleclick/domain/
│   ├── model/group/{GroupSummary,Group,GroupRequest,Post,PostMedia,PostMediaType,PostRequest,Reaction,
│   │                ReactionRequest,ReactionSummary,PostComment,PostCommentRequest,CommentLike}.kt
│   ├── repo/GroupRepo.kt
│   └── usecase/{GroupUseCase,GroupsPager,PostsPager,PostCommentsPager}.kt
├── data/src/commonMain/kotlin/com/doubleclick/data/
│   ├── remote/GroupApiService.kt
│   └── repo/GroupRepoImpl.kt
└── composeApp/src/
    ├── commonMain/.../core/image/ImagesPicker.kt (expect) + androidMain actual + iosMain stub
    ├── commonMain/.../ui/user/screens/groups/
    │   ├── list/{GroupsScreen,GroupsState,GroupsEvent,GroupsViewModel}.kt
    │   ├── create/{CreateGroupScreen,CreateGroupState,CreateGroupEvent,CreateGroupViewModel}.kt
    │   ├── group/{GroupScreen,GroupState,GroupEvent,GroupViewModel}.kt, edit/EditGroup*.kt
    │   ├── post/{PostEditorScreen,PostEditorState,PostEditorEvent,PostEditorViewModel}.kt
    │   ├── post/detail/{PostScreen,PostState,PostEvent,PostViewModel}.kt
    │   └── components/{GroupRow,GroupHeader,PostCard,PostMediaView,ReactionButton,ReactionPicker,CommentRow,ReplyRow,CommentInput}.kt
    └── commonTest/.../groups/*
```

---

### Task 1: Data layer and the groups list

**Files:**
- Create: every file under `domain/.../model/group/`, `repo/GroupRepo.kt`, `usecase/{GroupUseCase,GroupsPager,PostsPager,PostCommentsPager}.kt`, `data/.../remote/GroupApiService.kt`, `data/.../repo/GroupRepoImpl.kt`.
- Create: `ui/user/screens/groups/list/{GroupsScreen,GroupsState,GroupsEvent,GroupsViewModel}.kt` (replacing the "Coming soon" `GroupsScreen.kt`), `ui/user/screens/groups/components/GroupRow.kt`.
- Modify: `ui/user/tabs/GroupsTab.kt`, `ui/user/UserNavigation.kt` (`openGroup(groupId: String)`, `openCreateGroup()`), `core/di/AppModule.kt`, `strings.xml`, `AppIcons.kt`.
- Test: `commonTest/.../groups/{GroupsViewModelTest,FakeGroupRepo,GroupContractTest}.kt`.

**Interfaces:**
- **Models** mirror the backend plan's DTOs: `GroupSummary`, `Group`, `GroupRequest`, `Post`, `PostMedia(url, type: PostMediaType)`, `PostRequest`, `ReactionSummary`, `PostComment`, `PostCommentRequest`, `CommentLike`.
  - `enum class Reaction { LIKE, LOVE, HAHA, WOW, SAD, ANGRY }` with `@SerialName` values; an unknown value from the server decodes to null on `myReaction`.
  - `enum class PostMediaType { IMAGE, VIDEO }`.
- **`GroupRepo` / `GroupUseCase`** (the whole interface now; later tasks only use it):
  - `getGroups(query: String?, page)` → `ApiPagedResponse<GroupSummary>`;
  - `getGroup(id: String)`, `createGroup(GroupRequest)`, `updateGroup(id: Long, GroupRequest)` → `ApiBaseResponse<Group>`;
  - `getPosts(groupId: Long, page)` → `ApiPagedResponse<Post>`;
  - `getPost(id: Long)`, `createPost(groupId: Long, PostRequest)`, `updatePost(id: Long, PostRequest)` → `ApiBaseResponse<Post>`; `deletePost(id: Long)` → `ApiBaseResponse<Unit?>`;
  - `react(postId: Long, reaction: Reaction)`, `removeReaction(postId: Long)` → `ApiBaseResponse<ReactionSummary>`;
  - `getComments(postId: Long, page)`, `getReplies(commentId: Long, page)` → `ApiPagedResponse<PostComment>`;
  - `addComment(postId: Long, PostCommentRequest)` → `ApiBaseResponse<PostComment>`; `deleteComment(id: Long)` → `ApiBaseResponse<Unit?>`;
  - `likeComment(id: Long)`, `unlikeComment(id: Long)` → `ApiBaseResponse<CommentLike>`.
- **Pagers** reuse stage 1's `Pager<Q,T>`: `GroupsPager` (query: `String`), `PostsPager` (query: group id), `PostCommentsPager` (query: post id).
- **Groups list screen (the Groups tab):**
  - `GroupsState(items, paging fields, isLoading = true, isLoadingMore, error, loadMoreError, query, message)`; events `LoadMore`, `Retry`, `Refresh`, `QueryChanged(text)`, `ClearMessage`.
  - A search field with a 300 ms debounce (as `ChatUsersViewModel` does), a paged list of `GroupRow` (round image, name, "N posts"), a FAB "Create group", `AutoSkeleton` on the first load.
  - The empty state reads "No groups yet" with a "Create a group" button; an empty search result reads "No groups match your search.".
  - Tapping a row calls `openGroup(id.toString())`; Task 2 builds that screen. Until then it pushes a placeholder `GroupScreen(groupId: String)` at its final path, with a top bar and "Coming soon".

- [ ] **Step 1: Write failing tests:**
  - `GroupContractTest.decodesGroupAndPost`: decode one JSON sample of `GroupDto` and one of `PostDto` taken from the backend plan's shapes (with `imageUrl: null`, `myReaction: null`, a 2-item `media` list) → the fields land, and `myReaction == null`.
  - `GroupContractTest.unknownReactionBecomesNull`: `"myReaction":"CLAP"` decodes without throwing, as null.
  - `GroupsViewModelTest.loadsFirstPageOnStart`.
  - `searchWaits300msThenReloads`: three `QueryChanged` within 200 ms → no request before 300 ms, then exactly one, with the last text.
  - `stopsAtLastPageWithoutDuplicates`.
  - `errorThenRetry`.
- [ ] **Step 2: Run** `cd compose-app && ./gradlew :composeApp:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests and `./gradlew :composeApp:assembleDebug`. Expected: PASS and BUILD SUCCESSFUL. Manual, on the emulator: the Groups tab lists the two seeded groups ("Cairo Sellers", "Deals and Finds") with a skeleton first; search "cairo" leaves one; clearing the search brings both back.
- [ ] **Step 5: Commit** `git commit -m "compose-app: groups data layer and groups list"`

---

### Task 2: Create a group, the group page header, edit a group

**Files:**
- Create: `groups/create/{CreateGroupScreen,CreateGroupState,CreateGroupEvent,CreateGroupViewModel}.kt`, `groups/group/{GroupScreen,GroupState,GroupEvent,GroupViewModel}.kt` (replacing the placeholder), `groups/group/edit/{EditGroupScreen,EditGroupState,EditGroupEvent,EditGroupViewModel}.kt`, `groups/components/GroupHeader.kt`.
- Modify: `UserNavigation.kt` (`openEditGroup(groupId: Long)`), `AppModule.kt`, `strings.xml`.
- Test: `commonTest/.../groups/{CreateGroupViewModelTest,GroupViewModelTest,EditGroupViewModelTest}.kt`.

**Interfaces:**
- **Create group, one screen with three steps** (the old app's order):
  1. name (required, ≤ 100) and details (required, ≤ 2000);
  2. the group photo, with Skip;
  3. the cover photo, with Skip, then "Create".
  - Nothing is sent before "Create". Then: upload the chosen photos (existing `UploadUseCase`), `createGroup`, and replace this screen with the new group's page.
  - `CreateGroupState(step: Int, name, details, image: PickedImage?, cover: PickedImage?, isCreating, fieldErrors: Map<String, String>, message, createdGroupId: Long?)`; events `NameChanged`, `DetailsChanged`, `Next`, `Back`, `PickImage(PickedImage)`, `PickCover(PickedImage)`, `Skip`, `Create`.
  - `Next` on step 1 validates locally (both required); a 422 from the server puts its errors under the fields and returns to step 1.
  - A failed upload or create keeps everything the user entered; "Create" tries again, and a photo that was already uploaded isn't uploaded again.
- **Group page `GroupScreen(groupId: String)`** (a numeric or legacy id):
  - `GroupState(group: Group?, isLoading = true, error, message, gone: Boolean)`, with `canEdit` derived from `group.isOwner`; events `Retry`, `Refresh`, `GroupEdited`, `ClearMessage`. Task 3 adds the posts fields and events.
  - The header (`GroupHeader`): the cover as the background, the round group photo, the name, the details, and "Created by {owner} · {date}" where tapping the owner opens the chat with them (`openChat`), hidden when the owner is the caller.
  - Top bar actions: Share (`shareText(group.shareUrl)`), and for the owner only an Edit action → `EditGroupScreen`.
  - A load error shows `ErrorView` with Retry; a 404 shows "This group is no longer available." with a Back button.
- **Edit group `EditGroupScreen(groupId: Long)`:** name, details, change or remove the photo and the cover; Save calls `updateGroup` (the whole request: unchanged URLs are sent back as they are), then pops, and the group page shows the new data. A 403 shows the server's message. Field errors show under the fields.

- [ ] **Step 1: Write failing tests:**
  - `CreateGroupViewModelTest.step1NeedsNameAndDetails`: `Next` with a blank name → stays on step 1 with `fieldErrors["name"]`.
  - `skippingPhotosCreatesWithNullUrls`: Skip twice, `Create` → the fake received `GroupRequest(imageUrl = null, coverUrl = null)`, no upload call, and `state.createdGroupId` is set.
  - `uploadsThenCreates`: both photos picked → 2 uploads, then `createGroup` with both returned URLs.
  - `failedCreateKeepsInputAndRetryDoesNotReupload`: uploads succeed, `createGroup` errors → the fields are intact and `message` is set; `Create` again → still 2 upload calls in total, 2 create calls.
  - `createSendsOnce`: `Create` twice while the fake holds the request → 1 create call.
  - `serverFieldErrorReturnsToStep1`: a 422 with `errors.name` → `step == 1` and `fieldErrors["name"]` set.
  - `GroupViewModelTest.editIsOfferedOnlyToTheOwner` (Review Focus 5): `isOwner = true` → `state.canEdit`; false → not.
  - `missingGroupShowsGoneState`: a 404 → `state.gone == true`.
  - `EditGroupViewModelTest.saveSendsUnchangedUrlsBack`: only the name changed → the request carries the original `imageUrl` and `coverUrl`.
  - `forbiddenSaveShowsServerMessage`: a 403 body → `message` is the server's text.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests and `assembleDebug`. Manual, on the emulator: create a group with a photo and a cover (generated test images already on the emulator), land on its page, edit its name, share it (the share sheet shows `marktinhome://group/<id>`); open a seeded group as a non-owner: no Edit action.
- [ ] **Step 5: Commit** `git commit -m "compose-app: create group, group page, edit group"`

---

### Task 3: Posts — feed, reactions, create, edit, delete

**Files:**
- Create: `core/image/ImagesPicker.kt` (`expect fun rememberImagesPicker(maxCount: Int, onPicked: (List<PickedImage>) -> Unit, onFailed: (String) -> Unit): ImagesPicker`), the Android actual (`PickMultipleVisualMedia(maxCount)`, each photo re-encoded like `ImagePicker`), the iOS stub.
- Create: `groups/post/{PostEditorScreen,PostEditorState,PostEditorEvent,PostEditorViewModel}.kt`, `groups/components/{PostCard,PostMediaView,ReactionButton,ReactionPicker}.kt`.
- Modify: `groups/group/{GroupScreen,GroupState,GroupEvent,GroupViewModel}.kt` (the feed), `UserNavigation.kt` (`openPostEditor(groupId: Long, postJson: String?)`, `openPost(postId: Long)`), `AppModule.kt`, `strings.xml`.
- Test: `commonTest/.../groups/{GroupFeedTest,PostEditorViewModelTest}.kt`.

**Interfaces:**
- **Feed in the group page:** the header is the first item of one `LazyColumn`, then the posts, paged with `PostsPager`; `AutoSkeleton` on the first page; a FAB "New post" opens the editor.
  - `GroupState` gains `posts`, the paging fields, `isLoadingPosts`, `postsError`, `loadMoreError`; events `LoadMorePosts`, `RefreshPosts`, `React(postId, Reaction)`, `ToggleLike(postId)`, `DeletePost(postId)`, `PostSaved(postJson)`.
- **`PostCard`:** the author's avatar and name, the date, an "edited" mark, the text (collapsed after 6 lines with "See more"), the media, the reaction button with the count, "N comments" (opens the post page; Task 4 builds it, until then a placeholder `PostScreen(postId: Long)` at its final path), Share (`shareText(post.shareUrl)`), and an overflow menu with Edit (when `canEdit`) and Delete (when `canDelete`, with a confirmation dialog).
- **`PostMediaView`:** one photo full width; 2–10 photos as a pager with "1/3" dots, opening `ImageViewerScreen`; a video as its first frame with a play icon, opening `VideoPlayerScreen` (both exist from stage 2).
- **Reactions:**
  - a tap toggles: no reaction → `LIKE`; any reaction → removed;
  - a long press opens `ReactionPicker` (the six reactions in order); picking one sets it;
  - the change is optimistic: `myReaction` and `reactionCount` change at once; the response's `ReactionSummary` then replaces them; an error restores the previous values and shows a message;
  - quick changes on one post never race: a newer choice waits for or replaces the one in flight, and the server ends on the last one;
  - a 404 on any post action removes that post from the feed with "This post is no longer available.".
- **Post editor `PostEditorScreen(groupId: Long, postJson: String?)`** (`postJson` = the post being edited, as stage 1's order screen passes its order):
  - a text field (≤ 5000), "Add photos" (`rememberImagesPicker`, up to 10 in total), "Add video" (stage 2's `rememberVideoPicker`), thumbnails with a remove button each; photos and a video can't be mixed (the other button is disabled);
  - `PostEditorState(body, items: List<EditorMedia>, isPosting, uploaded: Int, message, fieldErrors)`; an `EditorMedia` is either an existing URL or a picked file with its upload state;
  - "Post" (or "Save"): check the limits, upload the picked files one by one (showing "Uploading 2 of 3"), then `createPost` or `updatePost`, then pop and hand the saved post back to the feed (`PostSaved`): a new post is put first, an edited one replaces its row;
  - a failed upload stops the run: nothing is posted, the files already uploaded keep their URLs, and "Post" resumes from the failed one;
  - Back while posting asks "Discard this post?" unless the request has already been sent; the network part runs in `NonCancellable`.

- [ ] **Step 1: Write failing tests** (fakes, `StandardTestDispatcher`):
  - `GroupFeedTest.reactionIsOptimisticAndRollsBack` (Review Focus 1): `ToggleLike` → the state shows `LIKE` and count + 1 before the fake answers; the fake errors → the old values are back and `message` is set.
  - `quickReactionChangesEndOnTheLastOne` (Review Focus 1): `React(LOVE)` then `React(WOW)` while the first is held → the last request the fake received is WOW, and the final state is WOW with the server's count.
  - `tapOnAReactedPostRemovesIt`: `myReaction = LOVE`, `ToggleLike` → `removeReaction` is called.
  - `reactingToADeletedPostRemovesIt` (Review Focus 3): the fake answers 404 → the post leaves `posts`, and the message is "This post is no longer available.".
  - `forbiddenDeleteShowsTheServerMessage` (Review Focus 5): `DeletePost` → 403 with a message → the post stays and `message` is the server's text.
  - `deleteRemovesThePost`.
  - `newPostAppearsOnceAndPagingDoesNotDuplicate` (Review Focus 4): 20 posts loaded of 40; `PostSaved` with a new post → it is first; `LoadMorePosts` returns a page that, because of the shift, repeats the last loaded post → no duplicate ids.
  - `editedPostReplacesItsRow`.
  - `PostEditorViewModelTest.failedUploadKeepsThePostBackAndRetryResumes` (Review Focus 2): 3 photos, the second upload fails → no `createPost` call, `message` set; `Post` again → uploads only the second and third (4 upload calls in total), then 1 `createPost` with 3 URLs in the picked order.
  - `postButtonSendsOnce` (Review Focus 2): `Post` twice while held → 1 `createPost`.
  - `emptyPostIsRefusedLocally`: no text, no media → no request, a message.
  - `photosAndVideoCannotMix`: a video picked → `canAddPhotos == false`.
  - `elevenPhotosAreRefused`: 10 present, pick 2 more → still 10 and a message.
  - `editPrefillsAndKeepsExistingMedia`: `postJson` with a body and 2 images → the state is prefilled; removing one and saving sends the other URL with no upload.
  - `leavingAfterTheRequestWasSentStillPosts`: dispose the scope after `createPost` was called and before the fake answers → the fake still got the full request.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the tests and `assembleDebug`. Manual, on the emulator: open "Cairo Sellers", see the 3 seeded posts; like one (the button pops), long-press and choose another reaction; create a text post, a post with 3 photos, a post with a short video; edit the text post; delete it; scroll to the end of the feed.
- [ ] **Step 5: Commit** `git commit -m "compose-app: group posts, reactions, post editor"`

---

### Task 4: The post page — comments, replies, comment likes — and the end-to-end run

**Files:**
- Create: `groups/post/detail/{PostScreen,PostState,PostEvent,PostViewModel}.kt` (replacing the placeholder), `groups/components/{CommentRow,ReplyRow,CommentInput}.kt`.
- Modify: `AppModule.kt`, `strings.xml`.
- Test: `commonTest/.../groups/PostViewModelTest.kt`.

**Interfaces:**
- **`PostScreen(postId: Long)`:** the ViewModel loads the post (`getPost`) and its comments (`PostCommentsPager`), oldest first.
  - One list: the post (the same `PostCard`, with its reaction button working as in the feed), then the comments; the input bar stays at the bottom (`imePadding`).
  - `PostState(post: Post?, isLoading = true, error, comments, paging fields, replies: Map<Long, RepliesUi>, input, replyingTo: PostComment?, isSending, message, gone)`.
  - Events: `LoadMoreComments`, `Refresh`, `InputChanged`, `Send`, `ReplyTo(comment)`, `CancelReply`, `ToggleReplies(commentId)`, `LoadMoreReplies(commentId)`, `ToggleLike(commentId)`, `DeleteComment(commentId)`, plus the post's own reaction and delete events.
- **`CommentRow`:** avatar, name, date, text, Like with its count, Reply, "View N replies" when `replyCount > 0`, and Delete in a menu when `canDelete` (with confirmation).
- **Replies** are loaded on the first "View N replies" (`getReplies`, paged) and shown indented under their comment with `ReplyRow` (Like, and Delete when allowed). "Hide replies" collapses them without losing them.
- **Sending:** `Send` with `replyingTo == null` adds a comment; the returned comment is appended at the end of the loaded list (or just counted when the last page isn't loaded yet). With `replyingTo`, it sends `parentCommentId` = that comment's id (tapping Reply on a reply targets its parent), opens that comment's replies and appends the reply there, and raises its `replyCount`. The post's `commentCount` goes up by one either way.
- **Likes** are optimistic, with rollback, like post reactions.
- **Deleted elsewhere:** a 404 or the 422 "You can only reply to a comment on this post." on an action against a comment removes that comment (and its replies) from the list with "This comment is no longer available."; a 404 on the post itself shows the "gone" state.

- [ ] **Step 1: Write failing tests:**
  - `loadsPostAndFirstCommentsPage`.
  - `newCommentAppearsOnceAtTheEnd` (Review Focus 4): all comments loaded; `Send` → the comment is last, `post.commentCount + 1`; a following `Refresh` returning it too → still once.
  - `replyGoesUnderItsCommentAndRaisesTheCount`: `ReplyTo(c1)`, `Send` → the request has `parentCommentId == c1.id`; `replies[c1.id]` contains it, `c1.replyCount + 1`, the reply bar is cleared.
  - `replyToAReplyTargetsTheParent`: `ReplyTo(replyOfC1)` → the request's `parentCommentId == c1.id`.
  - `repliesLoadOnFirstExpandOnly`: `ToggleReplies` twice more → 1 `getReplies` call.
  - `commentLikeIsOptimisticAndRollsBack`.
  - `replyingToADeletedCommentRemovesIt` (Review Focus 3): the fake answers 422 on `parentCommentId` (or 404) → the comment leaves the list with the message.
  - `deleteCommentRemovesItAndItsReplies`: the post's `commentCount` drops by 1 + the reply count.
  - `sendButtonSendsOnce`; `blankInputDoesNothing`.
  - `missingPostShowsGoneState`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** every test: `./gradlew :composeApp:testDebugUnitTest :composeApp:assembleDebug`. Expected: PASS and BUILD SUCCESSFUL, with no new compiler warnings.
- [ ] **Step 5: End-to-end on the emulator** (as `media-a`, with `media-b` through curl): open a seeded post; comment; `media-b` comments and replies through curl, pull to refresh and see them; expand replies; reply; like a comment and a reply; delete your own comment; open the post from the feed's "N comments" and from a new post; `adb logcat -b crash` stays empty. Screenshots (of our app only) of the groups list, a group page, the post editor with photos, and a post page with replies.
- [ ] **Step 6: Commit** `git commit -m "compose-app: post page with comments, replies and likes"`
