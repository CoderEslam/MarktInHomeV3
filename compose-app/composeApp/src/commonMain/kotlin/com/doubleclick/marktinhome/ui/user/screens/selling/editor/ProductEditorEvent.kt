package com.doubleclick.marktinhome.ui.user.screens.selling.editor

import com.doubleclick.marktinhome.core.image.PickedImage

sealed interface ProductEditorEvent {
    data class AddPhotos(val photos: List<PickedImage>) : ProductEditorEvent
    data class RemovePhoto(val id: Long) : ProductEditorEvent

    /** One place towards the front; the first photo is the cover. */
    data class MovePhotoLeft(val id: Long) : ProductEditorEvent
    data class NameChanged(val text: String) : ProductEditorEvent
    data class PriceChanged(val text: String) : ProductEditorEvent
    data class LastPriceChanged(val text: String) : ProductEditorEvent

    /** [PRODUCT_CONDITION_NEW] or [PRODUCT_CONDITION_USED]. */
    data class ConditionChanged(val condition: String) : ProductEditorEvent
    data class SelectParentCategory(val id: Long) : ProductEditorEvent
    data class SelectChildCategory(val id: Long) : ProductEditorEvent

    /** Null is "None". */
    data class SelectTrademark(val id: Long?) : ProductEditorEvent

    /** [hex] is `#RRGGBB`, or null for "No swatch". */
    data class AddColor(val name: String, val hex: String?) : ProductEditorEvent
    data class RemoveColor(val name: String) : ProductEditorEvent
    data class AddSize(val text: String) : ProductEditorEvent
    data class RemoveSize(val text: String) : ProductEditorEvent
    data class AddKeyword(val text: String) : ProductEditorEvent
    data class RemoveKeyword(val text: String) : ProductEditorEvent

    /** The description editor's HTML ("" when it is empty). */
    data class DescriptionChanged(val html: String) : ProductEditorEvent

    /** The categories or trademarks failed to load. */
    data object RetryOptions : ProductEditorEvent

    /** Uploads what is not uploaded yet, then creates or updates the product. */
    data object Save : ProductEditorEvent

    /** The user left while the photos were uploading: the product is not sent. */
    data object Discard : ProductEditorEvent
    data class Message(val message: String) : ProductEditorEvent
}
