package com.doubleclick.marktinhome.ui.user.screens.admin.form

import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.marktinhome.core.image.PickedImage

/** What the one admin form edits. Its name is what the screen carries (`AdminItemFormScreen.kind`). */
enum class AdminKind {
    CATEGORY, CHILD, TRADEMARK, AD;

    companion object {
        fun of(name: String): AdminKind = entries.firstOrNull { it.name == name } ?: CATEGORY
    }
}

data class AdminItemFormState(
    val kind: AdminKind = AdminKind.CATEGORY,
    /** The id being edited; null for a new item. */
    val itemId: Long? = null,
    val name: String = "",
    /** An ad's text. */
    val text: String = "",
    /** A category's sort order, as typed. */
    val sortOrder: String = "0",
    /** A sub-category's parent. */
    val parentId: Long? = null,
    /** The saved image, sent back as it is; null once removed. */
    val imageUrl: String? = null,
    /** A new image chosen here, uploaded on Save (then dropped: its URL moves to [imageUrl]). */
    val newImage: PickedImage? = null,
    /** The parents a sub-category can have (loaded for a sub-category only). */
    val parents: List<ParentCategory> = emptyList(),
    val isLoadingParents: Boolean = false,
    /** The upload and the save are in flight: further taps are ignored. */
    val isSaving: Boolean = false,
    /** Saved: the screen goes back (the lists reload). */
    val saved: Boolean = false,
    /** Anything was changed here: leaving asks "Discard changes?". */
    val hasDraft: Boolean = false,
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = "",
    /** Resource key (local check) or the server's text, per field: name, text, sortOrder, parentId, imageUrl. */
    val fieldErrors: Map<String, String> = emptyMap()
)
