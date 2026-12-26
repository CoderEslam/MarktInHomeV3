package com.doubleclick.marktinhome.ui.user.screens.groups

import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.core.image.PickedImage

/**
 * A group photo or cover chosen on this screen, and its URL once uploaded: a retry after a failed
 * save sends only what was not uploaded yet, and choosing another image drops the old URL.
 */
class PendingImage(val image: PickedImage) {
    var uploadedUrl: String? = null
}

/**
 * Uploads [pending] unless it already was, and returns its URL; on failure returns null and hands
 * [onError] the message to show (a 422 on `file` has no field on these screens: its text is the message).
 */
suspend fun UploadUseCase.uploadOnce(pending: PendingImage, onError: (String) -> Unit): String? {
    pending.uploadedUrl?.let { return it }
    var failed = false
    upload(pending.image.bytes, pending.image.fileName, pending.image.mimeType) { response ->
        when (response) {
            is RequestState.Success -> pending.uploadedUrl = response.data.data?.url?.takeIf { it.isNotEmpty() }
            is RequestState.Error -> {
                failed = true
                onError(response.toErrorDisplay(displayedFields = emptySet()).message.screenErrorKey())
            }
            else -> Unit
        }
    }
    // A success without a URL is a failure too.
    if (pending.uploadedUrl == null && !failed) onError(GENERIC_ERROR_KEY)
    return pending.uploadedUrl
}
