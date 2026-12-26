package com.doubleclick.marktinhome.ui.user.screens.selling.editor

import com.doubleclick.domain.model.catalog.ColorOption
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.Trademark
import com.doubleclick.marktinhome.ui.user.screens.groups.post.EditorMedia

/** A product has 1 to 10 photos (no video); the first one is its cover. */
const val PRODUCT_MAX_PHOTOS = 10

/** What the seller can change, to tell a draft from what the editor opened with. */
data class ProductDraft(
    val photoIds: List<Long> = emptyList(),
    val name: String = "",
    val price: String = "",
    val lastPrice: String = "",
    val condition: String = PRODUCT_CONDITION_NEW,
    val parentCategoryId: Long? = null,
    val childCategoryId: Long? = null,
    val trademarkId: Long? = null,
    val colors: List<ColorOption> = emptyList(),
    val sizes: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val descriptionHtml: String = ""
)

const val PRODUCT_CONDITION_NEW = "NEW"
const val PRODUCT_CONDITION_USED = "USED"

data class ProductEditorState(
    /** In the product's order; Remote ones are on the server, Local ones are uploaded by Save. */
    val photos: List<EditorMedia> = emptyList(),
    val name: String = "",
    /** The prices as typed; Save reads them and rounds them to cents. */
    val price: String = "",
    val lastPrice: String = "",
    val condition: String = PRODUCT_CONDITION_NEW,
    val parentCategoryId: Long? = null,
    val childCategoryId: Long? = null,
    /** Null is "None". */
    val trademarkId: Long? = null,
    val colors: List<ColorOption> = emptyList(),
    val sizes: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    /** The description as HTML from richeditor (empty when there is none). */
    val descriptionHtml: String = "",
    /** The choices of the category and trademark dropdowns, loaded when the editor opens. */
    val categories: List<ParentCategory> = emptyList(),
    val trademarks: List<Trademark> = emptyList(),
    // True from the start: the form waits for its dropdowns.
    val isLoadingOptions: Boolean = true,
    /** The dropdowns could not load: the editor shows ErrorView with Retry. */
    val optionsError: String = "",
    /** The uploads and the request are running: further taps are ignored. */
    val isSaving: Boolean = false,
    /** Picked photos uploaded so far, of [toUpload]: "Uploading photo 2 of 3". */
    val uploaded: Int = 0,
    val toUpload: Int = 0,
    /** The create or update request is out: leaving now still saves, so Back asks nothing. */
    val requestSent: Boolean = false,
    /** Resource key (local check) or the server's text, per field (`name`, `price`, `images`, ...). */
    val fieldErrors: Map<String, String> = emptyMap(),
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = "",
    /** Saved and handed to the other screens: the editor closes. */
    val savedProductId: Long? = null,
    /** Editing a product, not creating one. */
    val isEditing: Boolean = false,
    /** The edited product was deleted meanwhile (404): the editor shows [message], then closes. */
    val isGone: Boolean = false,
    /** What the editor opened with: anything else is a draft. */
    val original: ProductDraft = ProductDraft()
) {
    /** The sub-categories of the chosen parent. */
    val childCategories get() = categories.firstOrNull { it.id == parentCategoryId }?.children.orEmpty()

    /** How many more photos may be picked. */
    val photosLeft: Int get() = (PRODUCT_MAX_PHOTOS - photos.size).coerceAtLeast(0)

    val canAddPhotos: Boolean get() = !isSaving && photosLeft > 0

    /** Uploading picked photos (not sending the product yet). */
    val isUploading: Boolean get() = isSaving && uploaded < toUpload

    val draft: ProductDraft
        get() = ProductDraft(
            photoIds = photos.map { it.id },
            name = name.trim(),
            price = price.trim(),
            lastPrice = lastPrice.trim(),
            condition = condition,
            parentCategoryId = parentCategoryId,
            childCategoryId = childCategoryId,
            trademarkId = trademarkId,
            colors = colors,
            sizes = sizes,
            keywords = keywords,
            descriptionHtml = descriptionHtml
        )

    /** Changes that leaving would lose (not while saving): Back asks "Discard changes?" first. */
    val hasDraft: Boolean get() = !isSaving && savedProductId == null && !isGone && draft != original
}
