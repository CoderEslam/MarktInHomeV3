package com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer

sealed interface StoryViewerEvent {
    /** The next story; past a person's last one, the next person; past the last person, close. */
    data object Next : StoryViewerEvent
    /** The previous story; before a person's first one, the previous person's last. */
    data object Previous : StoryViewerEvent
    /** Held down, or a dialog opened: the story stays. */
    data object Pause : StoryViewerEvent
    data object Resume : StoryViewerEvent
    /** Deletes the story on screen, when it is mine (the screen asks first). */
    data object Delete : StoryViewerEvent
    /** One step of the ticker. */
    data object Tick : StoryViewerEvent
    data object Retry : StoryViewerEvent
    /** The screen was resumed / is no longer resumed (or left). */
    data object Shown : StoryViewerEvent
    data object Hidden : StoryViewerEvent
    data object ClearMessage : StoryViewerEvent
}
