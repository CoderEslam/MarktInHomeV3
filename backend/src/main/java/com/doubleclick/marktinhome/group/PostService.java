package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.catalog.dto.UserRef;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.MediaRules;
import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.group.dto.PostDto;
import com.doubleclick.marktinhome.group.dto.PostMediaDto;
import com.doubleclick.marktinhome.group.dto.PostRequest;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PostService {

    private final PostRepository posts;
    private final PostMediaRepository mediaRows;
    private final PostReactionRepository reactions;
    private final GroupService groups;
    private final UserRepository users;
    private final MediaRules media;

    public PostService(PostRepository posts, PostMediaRepository mediaRows, PostReactionRepository reactions,
                       GroupService groups, UserRepository users, MediaRules media) {
        this.posts = posts;
        this.mediaRows = mediaRows;
        this.reactions = reactions;
        this.groups = groups;
        this.users = users;
        this.media = media;
    }

    @Transactional(readOnly = true)
    public Page<PostDto> feed(long me, String groupIdOrLegacy, Pageable pageable) {
        Group g = groups.find(groupIdOrLegacy);
        Page<Post> page = posts.findByGroupIdOrderByCreatedAtDescIdDesc(g.getId(), pageable);
        Map<Long, PostDto> built = build(me, g, page.getContent());
        return page.map(p -> built.get(p.getId()));
    }

    @Transactional(readOnly = true)
    public PostDto get(long me, long id) {
        Post p = find(id);
        return build(me, groups.findById(p.getGroupId()), List.of(p)).get(p.getId());
    }

    @Transactional
    public PostDto create(long me, String groupIdOrLegacy, PostRequest req) {
        Group g = groups.find(groupIdOrLegacy);
        String body = clean(req.body());
        List<PostMediaDto> items = req.media() == null ? List.of() : req.media();
        requireContent(body, items);
        media.requirePostMedia(items, me, Map.of());
        Post p = posts.save(new Post(g.getId(), me, body, Timestamps.now()));
        saveMedia(p.getId(), items);
        return build(me, g, List.of(p)).get(p.getId());
    }

    @Transactional
    public PostDto update(long me, long id, PostRequest req) {
        Post p = lock(id);
        if (p.getAuthorId() != me) {
            throw ApiException.forbidden("Only the author can change this post.");
        }
        String body = clean(req.body());
        List<PostMediaDto> items = req.media() == null ? List.of() : req.media();
        requireContent(body, items);
        Map<String, PostMediaType> existing = new HashMap<>();
        mediaRows.findByPostIdInOrderByPostIdAscPositionAsc(List.of(id)).forEach(m -> existing.put(m.getUrl(), m.getType()));
        media.requirePostMedia(items, me, existing);
        mediaRows.deleteByPostId(id); // clears the persistence context
        p = find(id); // the row lock is still held
        p.setBody(body);
        p.setUpdatedAt(Timestamps.now());
        p = posts.save(p);
        saveMedia(id, items);
        return build(me, groups.findById(p.getGroupId()), List.of(p)).get(id);
    }

    @Transactional
    public void delete(long me, long id) {
        Post p = lock(id);
        Group g = groups.findById(p.getGroupId());
        if (p.getAuthorId() != me && g.getOwnerId() != me) {
            throw ApiException.forbidden("You can't delete this post.");
        }
        posts.deleteByPostId(id);
    }

    private Post lock(long id) {
        return posts.lockById(id).orElseThrow(() -> ApiException.notFound("Post not found."));
    }

    /** The post or a 404. */
    public Post find(long id) {
        return posts.findById(id).orElseThrow(() -> ApiException.notFound("Post not found."));
    }

    private static String clean(String body) {
        return body == null || body.isBlank() ? null : body.trim();
    }

    private static void requireContent(String body, List<PostMediaDto> items) {
        if (body == null && items.isEmpty()) {
            throw ApiException.unprocessable("body", "Write something or add a photo or video.");
        }
    }

    private void saveMedia(long postId, List<PostMediaDto> items) {
        List<PostMedia> rows = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            rows.add(new PostMedia(postId, items.get(i).url(), PostMediaType.valueOf(items.get(i).type()), i));
        }
        mediaRows.saveAll(rows);
    }

    /** Builds DTOs for the given posts of one group with a fixed number of queries. */
    private Map<Long, PostDto> build(long me, Group g, List<Post> list) {
        Map<Long, PostDto> out = new HashMap<>();
        if (list.isEmpty()) {
            return out;
        }
        List<Long> ids = list.stream().map(Post::getId).toList();
        Map<Long, List<PostMediaDto>> mediaByPost = new HashMap<>();
        for (PostMedia m : mediaRows.findByPostIdInOrderByPostIdAscPositionAsc(ids)) {
            mediaByPost.computeIfAbsent(m.getPostId(), k -> new ArrayList<>()).add(new PostMediaDto(m.getUrl(), m.getType().name()));
        }
        Map<Long, Integer> reactionCounts = counts(reactions.counts(ids));
        Map<Long, Integer> commentCounts = counts(posts.commentCounts(ids));
        Map<Long, String> mine = new HashMap<>();
        for (Object[] row : reactions.mine(me, ids)) {
            mine.put(((Number) row[0]).longValue(), (String) row[1]);
        }
        Map<Long, User> authors = new HashMap<>();
        users.findAllById(list.stream().map(Post::getAuthorId).distinct().toList()).forEach(u -> authors.put(u.getId(), u));
        for (Post p : list) {
            User a = authors.get(p.getAuthorId());
            out.put(p.getId(), new PostDto(p.getId(), p.getGroupId(),
                    new UserRef(a.getId(), a.getName(), a.getImageUrl()), p.getBody(),
                    mediaByPost.getOrDefault(p.getId(), List.of()),
                    Timestamps.format(p.getCreatedAt()), Timestamps.format(p.getUpdatedAt()),
                    p.getUpdatedAt().isAfter(p.getCreatedAt()),
                    reactionCounts.getOrDefault(p.getId(), 0), mine.get(p.getId()),
                    commentCounts.getOrDefault(p.getId(), 0),
                    p.getAuthorId() == me, p.getAuthorId() == me || g.getOwnerId() == me,
                    "marktinhome://group/" + p.getGroupId() + "/post/" + p.getId()));
        }
        return out;
    }

    private static Map<Long, Integer> counts(List<Object[]> rows) {
        Map<Long, Integer> m = new HashMap<>();
        for (Object[] r : rows) {
            m.put(((Number) r[0]).longValue(), ((Number) r[1]).intValue());
        }
        return m;
    }
}
