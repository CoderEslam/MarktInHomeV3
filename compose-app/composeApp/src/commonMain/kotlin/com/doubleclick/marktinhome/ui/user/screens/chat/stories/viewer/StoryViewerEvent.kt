package com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer

sealed interface StoryViewerEvent {
    /** The next story; past a person's last one, the next person; past the last person, close. */
    data object Next : StoryViewerEvent
    /** The previous story; before a person's first one, the previous person's last. */
    data object Previous : StoryViewerEvent
    /** Held down: the story stays until the finger lifts. */
    data object Pause : StoryViewerEvent
    data object Resume : StoryViewerEvent
    /** Delete was tapped on my story: "Delete this story?" asks about the story on screen now. */
    data object AskDelete : StoryViewerEvent
    data object CancelDelete : StoryViewerEvent
    /** Deletes the story [AskDelete] asked about (without one, the story on screen), when it is mine. */
    data object Delete : StoryViewerEvent
    /** The close button: the screen pops once, through [StoryViewerState.closed]. */
    data object Close : StoryViewerEvent
    /** One step of the ticker. */
    data object Tick : StoryViewerEvent
    data object Retry : StoryViewerEvent
    /** The screen was resumed / is no longer resumed (or left). */
    data object Shown : StoryViewerEvent
    data object Hidden : StoryViewerEvent
    data object ClearMessage : StoryViewerEvent
}
