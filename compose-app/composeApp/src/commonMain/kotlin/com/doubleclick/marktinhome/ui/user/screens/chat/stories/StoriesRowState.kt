package com.doubleclick.marktinhome.ui.user.screens.chat.stories

import com.doubleclick.domain.model.story.Story
import com.doubleclick.domain.model.story.StoryUser
import com.doubleclick.domain.model.user.UserRef

data class StoriesRowState(
    /** The signed-in user, for "Your story" (shown even when I have no story). */
    val me: UserRef = UserRef(),
    /** Everyone with a live story, as `GET stories` answers: mine first when I have one. */
    val users: List<StoryUser> = emptyList(),
    val isLoading: Boolean = true,
    /** A picked image is being uploaded and posted: the progress ring shows, further picks are ignored. */
    val isUploading: Boolean = false,
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = ""
) {
    /** My live stories, oldest first; empty when I have none. */
    val myStories: List<Story> get() = users.firstOrNull { it.mine }?.stories.orEmpty()

    /** The people I chat with who have a live story. */
    val others: List<StoryUser> get() = users.filterNot { it.mine }
}
