package com.doubleclick.marktinhome.ui.user.screens.chat.stories

import com.doubleclick.marktinhome.core.image.PickedImage

sealed interface StoriesRowEvent {
    /** Loads the stories again (the screen shows, a pull to refresh). */
    data object Load : StoriesRowEvent
    /** Uploads the picked image, posts it as my story, then loads again. */
    data class AddStory(val image: PickedImage) : StoriesRowEvent
    /** A message to show (a picker problem), or "" once it was shown. */
    data class Message(val message: String) : StoriesRowEvent
}
