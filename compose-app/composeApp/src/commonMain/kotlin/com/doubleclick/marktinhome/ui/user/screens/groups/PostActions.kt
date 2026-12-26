package com.doubleclick.marktinhome.ui.user.screens.groups

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.Reaction
import com.doubleclick.domain.model.group.ReactionSummary
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** "This post is no longer available.": the post was deleted meanwhile (a 404 on an action). */
const val POST_GONE_KEY = "post_gone"

/**
 * Reacting to a post and deleting it, for a screen that shows posts (the group's feed, the post page).
 * The screen keeps the posts: [find] reads one, [change] rewrites one, [remove] takes one away, and
 * [showMessage] shows a snackbar text (resource key or server text).
 *
 * - A reaction shows at once (my reaction and the count). The server's answer then replaces them; a
 *   failure puts back what the server last confirmed, with a message.
 * - Quick changes on one post never race: one request at a time per post, and a choice made while one
 *   is in flight is sent once it is answered, so the server always ends on the last choice.
 * - A 404 on any action takes the post away with [POST_GONE_KEY].
 * - Leaving the screen cancels neither a reaction (with the choice queued behind it) nor a delete.
 */
class PostActions(
    private val scope: CoroutineScope,
    private val groupUseCase: GroupUseCase,
    private val find: (postId: Long) -> Post?,
    private val change: (postId: Long, transform: (Post) -> Post) -> Unit,
    private val remove: (postId: Long) -> Unit,
    private val showMessage: (String) -> Unit
) {
    // Per post with a reaction request running: the reaction wanted now (null: none) and what the
    // server last confirmed (put back when the last choice fails).
    private val wanted = mutableMapOf<Long, Reaction?>()
    private val confirmed = mutableMapOf<Long, ReactionSummary>()
    private val deleting = mutableSetOf<Long>()

    /** A tap on the reaction button: no reaction becomes LIKE, any reaction is taken back. */
    fun toggleLike(postId: Long) {
        val post = find(postId) ?: return
        react(postId, if (post.myReaction == null) Reaction.LIKE else null)
    }

    /** Sets my reaction to [reaction], or takes it back when null. */
    fun react(postId: Long, reaction: Reaction?) {
        val post = find(postId) ?: return
        if (postId in deleting) return
        val running = wanted.containsKey(postId)
        if (!running && post.myReaction == reaction) return
        if (!running) confirmed[postId] = ReactionSummary(post.reactionCount, post.myReaction)
        wanted[postId] = reaction
        change(postId) { it.withReaction(reaction) }
        // The request in flight sends this choice once it is answered.
        if (running) return
        scope.launch {
            // Leaving the screen does not cancel a reaction the user chose, nor the newer one queued.
            withContext(NonCancellable) {
                try {
                    sendReactions(postId)
                } finally {
                    wanted.remove(postId)
                    confirmed.remove(postId)
                }
            }
        }
    }

    /** Sends the wanted reaction until the server has the last one (or a request fails). */
    private suspend fun sendReactions(postId: Long) {
        while (true) {
            val sent = wanted[postId]
            var summary: ReactionSummary? = null
            var failure: RequestState.Error? = null
            val answer: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit = { response ->
                when (response) {
                    is RequestState.Success -> summary = response.data.data
                    is RequestState.Error -> failure = response
                    else -> Unit
                }
            }
            if (sent == null) groupUseCase.removeReaction(postId, answer) else groupUseCase.react(postId, sent, answer)

            val error = failure
            val result = summary
            if (error?.code == StatusCode.NotFound) {
                gone(postId)
                return
            }
            if (result != null) confirmed[postId] = result
            when {
                // A newer choice came while this one was in flight: send it now.
                wanted[postId] != sent -> continue
                result != null -> change(postId) { it.copy(reactionCount = result.reactionCount, myReaction = result.myReaction) }
                else -> {
                    confirmed[postId]?.let { back -> change(postId) { it.copy(reactionCount = back.reactionCount, myReaction = back.myReaction) } }
                    showMessage(error?.message?.screenErrorKey() ?: GENERIC_ERROR_KEY)
                }
            }
            return
        }
    }

    /** Deletes the post (after the screen's confirmation); a second call while it runs is ignored. */
    fun delete(postId: Long) {
        if (find(postId) == null || !deleting.add(postId)) return
        scope.launch {
            // Leaving the screen does not cancel a delete the user confirmed.
            withContext(NonCancellable) {
                try {
                    groupUseCase.deletePost(postId) { response ->
                        when (response) {
                            is RequestState.Success -> remove(postId)
                            is RequestState.Error ->
                                if (response.code == StatusCode.NotFound) gone(postId)
                                // A 403 (rights changed meanwhile) shows the server's text.
                                else showMessage(response.message.screenErrorKey())
                            else -> Unit
                        }
                    }
                } finally {
                    deleting.remove(postId)
                }
            }
        }
    }

    private fun gone(postId: Long) {
        remove(postId)
        showMessage(POST_GONE_KEY)
    }
}

/** The post with my reaction set to [reaction], the count following (one per person). */
fun Post.withReaction(reaction: Reaction?): Post {
    val count = reactionCount + (if (reaction != null) 1 else 0) - (if (myReaction != null) 1 else 0)
    return copy(myReaction = reaction, reactionCount = count.coerceAtLeast(0))
}
