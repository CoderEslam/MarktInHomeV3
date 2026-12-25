package com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.usecase.StoryUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The stories full screen, from [startUserId]'s first one: each shows for [STORY_DURATION_MS],
 * counted by a ticker that waits while held, while a delete runs and while the screen is not
 * resumed (it ends with [screenModelScope] when the screen leaves).
 */
class StoryViewerViewModel(
    private val storyUseCase: StoryUseCase,
    private val startUserId: Long
) : BaseViewModel<StoryViewerState, StoryViewerEvent>(StoryViewerState()) {

    private var started = false
    private var loadJob: Job? = null
    private var tickerJob: Job? = null

    // Set before `launch`: a second tap right behind the first one must see it, so one story is
    // deleted once.
    private var deleting = false

    override val state = stateOnStart {
        if (!started) {
            started = true
            load()
        }
    }

    override fun onEvent(event: StoryViewerEvent) {
        when (event) {
            StoryViewerEvent.Next -> next()
            StoryViewerEvent.Previous -> previous()
            StoryViewerEvent.Pause -> updateState { it.copy(isHeld = true) }
            StoryViewerEvent.Resume -> updateState { it.copy(isHeld = false) }
            StoryViewerEvent.AskDelete -> askDelete()
            StoryViewerEvent.CancelDelete -> updateState { it.copy(confirmDeleteId = null) }
            StoryViewerEvent.Delete -> delete()
            StoryViewerEvent.Close -> updateState { it.copy(closed = true) }
            StoryViewerEvent.Tick -> tick()
            StoryViewerEvent.Retry -> load()
            StoryViewerEvent.Shown -> updateState { it.copy(isShown = true) }
            StoryViewerEvent.Hidden -> updateState { it.copy(isShown = false) }
            StoryViewerEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
        syncTicker()
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = screenModelScope.launch {
            storyUseCase.getStories { response ->
                when (response) {
                    is RequestState.Loading -> updateState { it.copy(isLoading = true, error = "") }
                    is RequestState.Success -> {
                        val users = response.data.data.orEmpty()
                        val index = users.indexOfFirst { it.user.id == startUserId }
                        updateState {
                            it.copy(
                                // Their stories ended since the row showed them: nothing to view.
                                users = if (index >= 0) users else emptyList(),
                                userIndex = index.coerceAtLeast(0),
                                storyIndex = 0,
                                elapsedMs = 0,
                                isLoading = false
                            )
                        }
                    }
                    is RequestState.Error -> updateState {
                        it.copy(isLoading = false, error = response.message.screenErrorKey())
                    }
                    else -> Unit
                }
            }
            syncTicker()
        }
    }

    private fun tick() {
        if (!currentState.isPlaying) return
        val elapsed = currentState.elapsedMs + STORY_TICK_MS
        if (elapsed >= STORY_DURATION_MS) next() else updateState { it.copy(elapsedMs = elapsed) }
    }

    private fun next() {
        // The indexes change when the delete ends: moving now could skip or repeat a story.
        if (currentState.isDeleting) return
        val user = currentState.currentUser ?: return
        updateState {
            when {
                it.storyIndex + 1 < user.stories.size -> it.copy(storyIndex = it.storyIndex + 1, elapsedMs = 0)
                it.userIndex + 1 < it.users.size -> it.copy(userIndex = it.userIndex + 1, storyIndex = 0, elapsedMs = 0)
                else -> it.copy(closed = true)
            }
        }
    }

    private fun previous() {
        if (currentState.isDeleting || currentState.currentUser == null) return
        updateState {
            when {
                it.storyIndex > 0 -> it.copy(storyIndex = it.storyIndex - 1, elapsedMs = 0)
                it.userIndex > 0 -> it.copy(
                    userIndex = it.userIndex - 1,
                    storyIndex = it.users[it.userIndex - 1].stories.lastIndex.coerceAtLeast(0),
                    elapsedMs = 0
                )
                // The very first story starts again.
                else -> it.copy(elapsedMs = 0)
            }
        }
    }

    /** Opens "Delete this story?" about my story on screen (the ticker waits while it is open). */
    private fun askDelete() {
        if (currentState.currentUser?.mine != true) return
        val story = currentState.currentStory ?: return
        updateState { it.copy(confirmDeleteId = story.id) }
    }

    /**
     * `DELETE stories/{id}` for the story the dialog asked about (the one on screen when it opened, even
     * if the viewer moved on since); then the story after it shows, or the viewer closes.
     */
    private fun delete() {
        val asked = currentState.confirmDeleteId
        updateState { it.copy(confirmDeleteId = null) }
        if (deleting) return
        val storyId = asked
            ?: currentState.currentStory?.id?.takeIf { currentState.currentUser?.mine == true }
            ?: return
        if (currentState.users.none { user -> user.mine && user.stories.any { it.id == storyId } }) return
        deleting = true
        updateState { it.copy(isDeleting = true, message = "") }
        screenModelScope.launch {
            try {
                storyUseCase.delete(storyId) { response ->
                    when (response) {
                        is RequestState.Success -> removeStory(storyId)
                        // Already gone (it expired): the same as deleted.
                        is RequestState.Error -> if (response.code == StatusCode.NotFound) {
                            removeStory(storyId)
                        } else {
                            val display = response.toErrorDisplay(displayedFields = emptySet())
                            updateState { it.copy(message = display.message.screenErrorKey()) }
                        }
                        else -> Unit
                    }
                }
            } finally {
                deleting = false
                updateState { it.copy(isDeleting = false) }
                syncTicker()
            }
        }
    }

    /**
     * Drops the story; the indexes then point at the story shown before (when the dropped one came before
     * it), the story after it, or the viewer closes.
     */
    private fun removeStory(id: Long) = updateState { state ->
        val owner = state.users.indexOfFirst { user -> user.stories.any { it.id == id } }
        if (owner < 0) return@updateState state
        val removedIndex = state.users[owner].stories.indexOfFirst { it.id == id }
        val left = state.users[owner].stories.filterNot { it.id == id }
        val users = if (left.isEmpty()) {
            state.users.filterIndexed { index, _ -> index != owner }
        } else {
            state.users.mapIndexed { index, user -> if (index == owner) user.copy(stories = left) else user }
        }
        var userIndex = state.userIndex
        var storyIndex = state.storyIndex
        when {
            owner < userIndex && left.isEmpty() -> userIndex--
            owner == userIndex && left.isEmpty() -> storyIndex = 0
            owner == userIndex && removedIndex < storyIndex -> storyIndex--
            owner == userIndex && storyIndex >= left.size -> {
                userIndex++
                storyIndex = 0
            }
        }
        state.copy(
            users = users,
            userIndex = userIndex,
            storyIndex = storyIndex,
            // The story on screen goes on where it was, unless it is the one that went.
            elapsedMs = if (owner == state.userIndex && removedIndex == state.storyIndex) 0 else state.elapsedMs,
            closed = state.closed || userIndex >= users.size
        )
    }

    /** Runs the ticker while [StoryViewerState.isPlaying], and only then. */
    private fun syncTicker() {
        if (currentState.isPlaying) {
            if (tickerJob?.isActive != true) {
                tickerJob = screenModelScope.launch {
                    while (true) {
                        delay(STORY_TICK_MS)
                        onEvent(StoryViewerEvent.Tick)
                    }
                }
            }
        } else {
            tickerJob?.cancel()
            tickerJob = null
        }
    }
}
