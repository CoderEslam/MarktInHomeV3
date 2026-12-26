package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.catalog.dto.UserRef;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.group.dto.CommentLikeDto;
import com.doubleclick.marktinhome.group.dto.PostCommentDto;
import com.doubleclick.marktinhome.group.dto.PostCommentRequest;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service("postCommentService")
public class CommentService {

    private static final String REPLY_MESSAGE = "You can only reply to a comment on this post.";

    private final PostCommentRepository comments;
    private final CommentLikeRepository likes;
    private final PostRepository posts;
    private final GroupRepository groups;
    private final UserRepository users;

    public CommentService(PostCommentRepository comments, CommentLikeRepository likes, PostRepository posts,
                          GroupRepository groups, UserRepository users) {
        this.comments = comments;
        this.likes = likes;
        this.posts = posts;
        this.groups = groups;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public Page<PostCommentDto> list(long me, long postId, Pageable pageable) {
        Post p = post(postId);
        Page<PostComment> page = comments.findByPostIdAndParentCommentIdIsNullOrderByCreatedAtAscIdAsc(postId, pageable);
        Map<Long, PostCommentDto> built = build(me, p, page.getContent(), true);
        return page.map(c -> built.get(c.getId()));
    }

    @Transactional(readOnly = true)
    public Page<PostCommentDto> replies(long me, long commentId, Pageable pageable) {
        PostComment parent = comment(commentId);
        if (parent.getParentCommentId() != null) {
            throw ApiException.notFound("Comment not found."); // a reply has no replies of its own
        }
        Page<PostComment> page = comments.findByParentCommentIdOrderByCreatedAtAscIdAsc(commentId, pageable);
        Map<Long, PostCommentDto> built = build(me, post(parent.getPostId()), page.getContent(), false);
        return page.map(c -> built.get(c.getId()));
    }

    @Transactional
    public PostCommentDto create(long me, long postId, PostCommentRequest req) {
        // Lock order is post, then parent comment, as in the post delete cascade; the reverse deadlocks.
        Post p = posts.shareLockById(postId).orElseThrow(() -> ApiException.notFound("Post not found."));
        Long parentId = req.parentCommentId();
        if (parentId != null) {
            PostComment parent = comments.shareLockById(parentId).orElse(null);
            if (parent == null || parent.getParentCommentId() != null || parent.getPostId() != postId) {
                throw ApiException.unprocessable("parentCommentId", REPLY_MESSAGE);
            }
        }
        PostComment c;
        try {
            c = comments.saveAndFlush(new PostComment(postId, me, parentId, req.body().trim(), Timestamps.now()));
        } catch (DataIntegrityViolationException e) {
            if (parentId != null) {
                throw ApiException.unprocessable("parentCommentId", REPLY_MESSAGE); // parent deleted meanwhile
            }
            throw ApiException.notFound("Post not found."); // deleted between the check and the insert
        }
        return build(me, p, List.of(c), false).get(c.getId());
    }

    @Transactional
    public void delete(long me, long commentId) {
        PostComment c = comment(commentId);
        Post p = post(c.getPostId());
        Group g = groups.findById(p.getGroupId()).orElseThrow(() -> ApiException.notFound("Post not found."));
        if (c.getUserId() != me && p.getAuthorId() != me && g.getOwnerId() != me) {
            throw ApiException.forbidden("You can't delete this comment.");
        }
        comments.deleteByCommentId(commentId);
    }

    /** Idempotent: liking twice leaves one row. */
    @Transactional
    public CommentLikeDto like(long me, long commentId) {
        requireComment(commentId);
        try {
            likes.add(commentId, me);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.notFound("Comment not found."); // deleted between the check and the insert
        }
        return summary(me, commentId);
    }

    @Transactional
    public CommentLikeDto unlike(long me, long commentId) {
        requireComment(commentId);
        likes.remove(commentId, me);
        return summary(me, commentId);
    }

    private CommentLikeDto summary(long me, long commentId) {
        List<Long> ids = List.of(commentId);
        int count = likes.counts(ids).stream().mapToInt(r -> ((Number) r[1]).intValue()).sum();
        return new CommentLikeDto(count, !likes.mine(me, ids).isEmpty());
    }

    private void requireComment(long id) {
        if (!comments.existsById(id)) {
            throw ApiException.notFound("Comment not found.");
        }
    }

    private PostComment comment(long id) {
        return comments.findById(id).orElseThrow(() -> ApiException.notFound("Comment not found."));
    }

    private Post post(long id) {
        return posts.findById(id).orElseThrow(() -> ApiException.notFound("Post not found."));
    }

    /** Builds DTOs for comments of one post with a fixed number of queries. */
    private Map<Long, PostCommentDto> build(long me, Post p, List<PostComment> list, boolean withReplyCounts) {
        Map<Long, PostCommentDto> out = new HashMap<>();
        if (list.isEmpty()) {
            return out;
        }
        long groupOwner = groups.findById(p.getGroupId()).map(Group::getOwnerId).orElse(-1L);
        List<Long> ids = list.stream().map(PostComment::getId).toList();
        Map<Long, Integer> replyCounts = new HashMap<>();
        if (withReplyCounts) {
            comments.replyCounts(ids).forEach(r -> replyCounts.put(((Number) r[0]).longValue(), ((Number) r[1]).intValue()));
        }
        Map<Long, Integer> likeCounts = new HashMap<>();
        likes.counts(ids).forEach(r -> likeCounts.put(((Number) r[0]).longValue(), ((Number) r[1]).intValue()));
        Set<Long> mine = new HashSet<>();
        likes.mine(me, ids).forEach(n -> mine.add(n.longValue()));
        Map<Long, User> authors = new HashMap<>();
        users.findAllById(list.stream().map(PostComment::getUserId).distinct().toList())
                .forEach(u -> authors.put(u.getId(), u));
        for (PostComment c : list) {
            User a = authors.get(c.getUserId());
            out.put(c.getId(), new PostCommentDto(c.getId(), c.getPostId(), c.getParentCommentId(),
                    new UserRef(a.getId(), a.getName(), a.getImageUrl()), c.getBody(),
                    Timestamps.format(c.getCreatedAt()), likeCounts.getOrDefault(c.getId(), 0),
                    mine.contains(c.getId()), replyCounts.getOrDefault(c.getId(), 0),
                    c.getUserId() == me || p.getAuthorId() == me || groupOwner == me));
        }
        return out;
    }
}
