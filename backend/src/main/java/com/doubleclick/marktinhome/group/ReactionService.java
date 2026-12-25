package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.group.dto.ReactionSummaryDto;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ReactionService {

    private final PostRepository posts;
    private final PostReactionRepository reactions;

    public ReactionService(PostRepository posts, PostReactionRepository reactions) {
        this.posts = posts;
        this.reactions = reactions;
    }

    /** Atomic upsert: parallel calls from one user converge on one row and never fail on the primary key. */
    @Transactional
    public ReactionSummaryDto react(long me, long postId, ReactionType reaction) {
        requirePost(postId);
        try {
            reactions.upsert(postId, me, reaction.name());
        } catch (DataIntegrityViolationException e) {
            throw ApiException.notFound("Post not found."); // the post was deleted between the check and the insert
        }
        return summary(me, postId);
    }

    @Transactional
    public ReactionSummaryDto remove(long me, long postId) {
        requirePost(postId);
        reactions.remove(postId, me);
        return summary(me, postId);
    }

    private void requirePost(long postId) {
        if (!posts.existsById(postId)) {
            throw ApiException.notFound("Post not found.");
        }
    }

    private ReactionSummaryDto summary(long me, long postId) {
        List<Long> ids = List.of(postId);
        int count = reactions.counts(ids).stream().mapToInt(r -> ((Number) r[1]).intValue()).sum();
        String mine = reactions.mine(me, ids).stream().map(r -> (String) r[1]).findFirst().orElse(null);
        return new ReactionSummaryDto(count, mine);
    }
}
