package com.doubleclick.domain.model.story

import com.doubleclick.domain.model.user.UserRef
import kotlinx.serialization.Serializable

/** A person's live stories, oldest first; [mine] marks the signed-in user's own. */
@Serializable
data class StoryUser(
    val user: UserRef = UserRef(),
    val mine: Boolean = false,
    val stories: List<Story> = emptyList()
)
