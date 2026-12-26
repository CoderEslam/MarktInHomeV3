package com.doubleclick.marktinhome.ui.user.screens.groups

import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.core.image.PickedImage

/**
 * Uploads a group photo or cover and returns its URL; on failure returns null and hands [onError]
 * the message to show (a 422 on `file` has no field on these screens: its text is the message).
 * The caller keeps the URL and drops the bytes, so a retry after a failed save never uploads it again.
 */
suspend fun UploadUseCase.uploadImage(image: PickedImage, onError: (String) -> Unit): String? =
    uploadFile(image.bytes, image.fileName, image.mimeType, onError)

/** [uploadImage] for any picked file (a post's photo or video). */
suspend fun UploadUseCase.uploadFile(bytes: ByteArray, fileName: String, mimeType: String, onError: (String) -> Unit): String? {
    var url: String? = null
    var failed = false
    upload(bytes, fileName, mimeType) { response ->
        when (response) {
            is RequestState.Success -> url = response.data.data?.url?.takeIf { it.isNotEmpty() }
            is RequestState.Error -> {
                failed = true
                onError(response.toErrorDisplay(displayedFields = emptySet()).message.screenErrorKey())
            }
            else -> Unit
        }
    }
    // A success without a URL is a failure too.
    if (url == null && !failed) onError(GENERIC_ERROR_KEY)
    return url
}
