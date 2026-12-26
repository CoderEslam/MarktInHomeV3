# Stage 3 — decisions made during the build, and follow-ups

Branch `rebuild/stage-3`, stacked on `rebuild/stage-2`. Plans: `docs/superpowers/plans/2026-12-26-stage3-backend.md` and `docs/superpowers/plans/2026-12-26-stage3-compose-app.md`.

## Backend (done: commits 7ffa816..304b9a4, 209 tests passing)

### What the rebuild changes compared with the old app (from the plan, shown to the owner)
- **Posts:** text-only posts are allowed. On edit, the post starts from its existing text and media. The group's owner can also delete any post in the group.
- **Groups:** only the group's owner can edit a group. A group is saved only at "Create".
- **Comments:** a comment can be deleted by its author, the post's author or the group's owner. Replies can be liked.
- **Order:** posts are newest first and comments oldest first, both in pages.

### Rulings (decisions taken on the owner's behalf)
1. **Live counts.** Group post counts and post comment counts are counted with a database count, not stored, so they can never drift. Cost if wrong: none.
2. **Post edit and delete lock the post row**, so two edits at once can't merge their media and an edit racing a delete ends cleanly. Cost if wrong: a second edit waits a moment.
3. **Locks on new comments.** A new comment or reply locks the post first, then the parent comment. That is the same order as a post delete, so the two can't deadlock. Cost if wrong: a reply waits briefly behind an in-flight post edit or delete.
4. **Media type on edit.** A media URL the post already holds is accepted on edit only with its same type, so a photo can't be re-labelled as a video.
5. **Readable validation messages,** for example "Add 1 to 10 photos, or a single video." and "Write a comment of up to 2000 characters.".
6. **Dev seed data:** two sample groups ("Cairo Sellers" and "Deals and Finds") with posts, comments, a reply and reactions, created in the dev profile when there are no groups yet.

### Reviews
- Each task was reviewed.
- Task 2 needed one fix round: the concurrent-edit lock, the media type, six missing tests, and the field of an error.
- The whole-backend review found nothing critical or important. Its five small items were fixed.
- The re-check found that one of those fixes reversed the lock order. That was fixed with a deterministic test.

### Follow-ups
- **Before data import (stage 5):** the importer must set `updated_at = created_at`, or imported posts show as "edited". Old shared *post* links (`…/{groupKey}/{postKey}`) need a legacy post lookup; group links already work.
- **If groups grow:** add an index for the groups list order, and a trigram index for name search.
- **Contract:** an unknown reaction value answers 422 on `body`, not on `reaction`. The app sends the enum only.
- **Deferred minor test gaps:**
  - a negative test for the group "unchanged URL" rule;
  - auth checks on every group path;
  - replies paging;
  - the seeder's skip paths;
  - concurrent comment likes;
  - the reply-insert fallback branch;
  - two tests that pass against the old code too: the deleted-parent check and the new comment `canDelete` assertions.
- **Small leftovers:** a non-author with an over-long post gets 422 before 403 (nothing leaks); test-helper and import-order nits.
