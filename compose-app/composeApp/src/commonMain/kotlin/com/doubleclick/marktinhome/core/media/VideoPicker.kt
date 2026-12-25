package com.doubleclick.marktinhome.core.media

import androidx.compose.runtime.Composable

/**
 * Gallery picker for one MP4 video of at most [MAX_MEDIA_BYTES] (the size is checked before the file is
 * read). Problems go to [onFailed] as string-resource keys. Android: `PickVisualMedia(VideoOnly)`.
 */
@Composable
expect fun rememberVideoPicker(onPicked: (PickedFile) -> Unit, onFailed: (String) -> Unit): MediaPicker
