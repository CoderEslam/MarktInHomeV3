package com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer

import com.doubleclick.domain.model.story.Story
import com.doubleclick.domain.model.story.StoryUser
import kotlin.time.Clock
import kotlin.time.Instant

/** How long one story shows before the next one. */
const val STORY_DURATION_MS = 5_000L

/** Step of the viewer's ticker; each step moves the progress bar. */
const val STORY_TICK_MS = 50L

/** Whole minutes since [createdAt] (the backend's ISO UTC time), never negative; null when it is not a time. */
fun storyAgeMinutes(createdAt: String, now: Instant = Clock.System.now()): Long? =
    try {
        (now - Instant.parse(createdAt)).inWholeMinutes.coerceAtLeast(0)
    } catch (_: IllegalArgumentException) {
        null
    }

data class StoryViewerState(
    /** Everyone with a live story, mine first; emptied when the requested person has none any more. */
    val users: List<StoryUser> = emptyList(),
    val userIndex: Int = 0,
    val storyIndex: Int = 0,
    /** Time the current story has been on screen. */
    val elapsedMs: Long = 0,
    val isLoading: Boolean = true,
    /** Resource key or ServerMessage text of a failed load, shown with Retry. */
    val error: String = "",
    /** Held down by a finger: the ticker waits. */
    val isHeld: Boolean = false,
    /** My story "Delete this story?" is asking about; while it is open the ticker waits. */
    val confirmDeleteId: Long? = null,
    /** The screen is resumed; while it is not, the ticker waits. */
    val isShown: Boolean = true,
    /** My story's delete is in flight: the ticker waits, further deletes are ignored. */
    val isDeleting: Boolean = false,
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = "",
    /** Past the last story (or the last one was deleted): the screen closes. */
    val closed: Boolean = false
) {
    val currentUser: StoryUser? get() = users.getOrNull(userIndex)

    val currentStory: Story? get() = currentUser?.stories?.getOrNull(storyIndex)

    /** The current story's bar, from 0 to 1. */
    val progress: Float get() = (elapsedMs.toFloat() / STORY_DURATION_MS).coerceIn(0f, 1f)

    /** Loaded, and nothing to show (the stories ended before the viewer opened). */
    val isEmpty: Boolean get() = !isLoading && error.isEmpty() && currentStory == null

    /** Whether the ticker runs. */
    val isPlaying: Boolean
        get() = currentStory != null && !closed && !isHeld && confirmDeleteId == null && isShown && !isDeleting
}
