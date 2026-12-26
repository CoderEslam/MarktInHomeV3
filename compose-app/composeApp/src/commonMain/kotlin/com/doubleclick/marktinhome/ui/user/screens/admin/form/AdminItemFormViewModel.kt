package com.doubleclick.marktinhome.ui.user.screens.admin.form

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.json
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.Ad
import com.doubleclick.domain.model.catalog.AdRequest
import com.doubleclick.domain.model.catalog.CategoryRequest
import com.doubleclick.domain.model.catalog.ChildCategory
import com.doubleclick.domain.model.catalog.ChildCategoryRequest
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.Trademark
import com.doubleclick.domain.model.catalog.TrademarkRequest
import com.doubleclick.domain.usecase.AdminCatalogUseCase
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminCatalogUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.uploadImage
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FORM_FIELDS = setOf("name", "text", "sortOrder", "parentId", "imageUrl")

/**
 * One form for a category, a sub-category, a trademark or an ad ([kind]): it edits the item in
 * [itemJson] (null for a new one); [parentId] is the parent a new sub-category starts with. An image
 * chosen here is uploaded first (like EditGroup), then the item is saved.
 */
class AdminItemFormViewModel(
    private val catalogUseCase: CatalogUseCase,
    private val adminUseCase: AdminCatalogUseCase,
    private val uploadUseCase: UploadUseCase,
    kind: String,
    itemJson: String?,
    parentId: Long?
) : BaseViewModel<AdminItemFormState, AdminItemFormEvent>(prefilled(AdminKind.of(kind), itemJson, parentId)) {

    private val kind = currentState.kind

    // Set before `launch`, see EditGroupViewModel.
    private var saving = false
    private var loadingParents = false
    private var parentsLoaded = false

    override val state = stateOnStart { if (this.kind == AdminKind.CHILD && !parentsLoaded) loadParents() }

    override fun onEvent(event: AdminItemFormEvent) {
        when (event) {
            is AdminItemFormEvent.NameChanged -> edit { it.copy(name = event.text, fieldErrors = it.fieldErrors - "name") }
            is AdminItemFormEvent.TextChanged -> edit { it.copy(text = event.text, fieldErrors = it.fieldErrors - "text") }
            is AdminItemFormEvent.SortOrderChanged -> edit { it.copy(sortOrder = event.text, fieldErrors = it.fieldErrors - "sortOrder") }
            is AdminItemFormEvent.ParentChosen -> edit { it.copy(parentId = event.id, fieldErrors = it.fieldErrors - "parentId") }
            is AdminItemFormEvent.PickImage -> if (!saving) edit { it.copy(newImage = event.image, fieldErrors = it.fieldErrors - "imageUrl") }
            AdminItemFormEvent.RemoveImage -> if (!saving) edit { it.copy(newImage = null, imageUrl = null, fieldErrors = it.fieldErrors - "imageUrl") }
            AdminItemFormEvent.ReloadParents -> loadParents()
            AdminItemFormEvent.Save -> save()
            is AdminItemFormEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    private fun edit(reducer: (AdminItemFormState) -> AdminItemFormState) = updateState { reducer(it).copy(hasDraft = true) }

    private fun loadParents() {
        if (loadingParents) return
        loadingParents = true
        screenModelScope.launch {
            try {
                catalogUseCase.getCategories { response ->
                    when (response) {
                        RequestState.Loading -> updateState { it.copy(isLoadingParents = true, message = "") }
                        is RequestState.Success -> {
                            parentsLoaded = true
                            updateState { it.copy(parents = response.data.data.orEmpty(), isLoadingParents = false) }
                        }
                        is RequestState.Error -> updateState { it.copy(isLoadingParents = false, message = response.message.screenErrorKey()) }
                        RequestState.Idle -> Unit
                    }
                }
            } finally {
                loadingParents = false
            }
        }
    }

    private fun save() {
        if (saving || currentState.saved) return
        val form = currentState
        val errors = localErrors(form)
        if (errors.isNotEmpty()) {
            updateState { it.copy(fieldErrors = errors) }
            return
        }
        saving = true
        updateState { it.copy(isSaving = true, message = "", fieldErrors = emptyMap()) }
        screenModelScope.launch {
            // Leaving the screen does not cancel a save the admin asked for.
            withContext(NonCancellable) {
                try {
                    // Once uploaded, the bytes are dropped and the URL kept: a retry after a failed
                    // save sends the URL without uploading again.
                    val imageUrl = form.newImage?.let { picked ->
                        val url = uploadUseCase.uploadImage(picked) { message -> updateState { it.copy(message = message) } }
                            ?: return@withContext
                        updateState { it.copy(newImage = null, imageUrl = url) }
                        url
                    } ?: form.imageUrl
                    send(form, imageUrl)
                } finally {
                    saving = false
                    updateState { it.copy(isSaving = false) }
                }
            }
        }
    }

    private suspend fun send(form: AdminItemFormState, imageUrl: String?) {
        val id = form.itemId
        val name = form.name.trim()
        when (kind) {
            AdminKind.CATEGORY -> {
                val request = CategoryRequest(name, imageUrl, form.sortOrder.trim().ifEmpty { "0" }.toInt())
                if (id == null) adminUseCase.createCategory(request, ::finish) else adminUseCase.updateCategory(id, request, ::finish)
            }
            AdminKind.CHILD -> {
                val request = ChildCategoryRequest(form.parentId ?: 0, name, imageUrl)
                if (id == null) adminUseCase.createChildCategory(request, ::finish) else adminUseCase.updateChildCategory(id, request, ::finish)
            }
            AdminKind.TRADEMARK -> {
                val request = TrademarkRequest(name, imageUrl)
                if (id == null) adminUseCase.createTrademark(request, ::finish) else adminUseCase.updateTrademark(id, request, ::finish)
            }
            AdminKind.AD -> {
                val request = AdRequest(form.text.trim().ifEmpty { null }, imageUrl.orEmpty())
                if (id == null) adminUseCase.createAd(request, ::finish) else adminUseCase.updateAd(id, request, ::finish)
            }
        }
    }

    private fun finish(response: RequestState<*>) {
        when (response) {
            is RequestState.Success<*> -> {
                AdminCatalogUpdates.changed()
                updateState { it.copy(saved = true) }
            }
            is RequestState.Error -> updateState {
                val display = response.toErrorDisplay(FORM_FIELDS)
                val conflict = ServerMessage.unwrap(response.message)?.takeIf { response.code == StatusCode.Conflict }
                when {
                    // A 409 ("A trademark with this name already exists.") is about the name; an ad
                    // has no name, so its 409 is the message (below).
                    conflict != null && kind != AdminKind.AD -> it.copy(fieldErrors = mapOf("name" to conflict))
                    // A 403 ("Only admins can do this.") has no field: its text is the message.
                    else -> it.copy(
                        message = display.message.takeIf { m -> m.isNotEmpty() }?.screenErrorKey().orEmpty(),
                        fieldErrors = display.fieldErrors
                    )
                }
            }
            else -> Unit
        }
    }

    /** The app's own check, as string-resource keys per field; empty when the form is fine. */
    private fun localErrors(form: AdminItemFormState): Map<String, String> = buildMap {
        if (kind != AdminKind.AD && form.name.isBlank()) put("name", "admin_name_empty")
        if (kind == AdminKind.CATEGORY && form.sortOrder.isNotBlank() && form.sortOrder.trim().toIntOrNull() == null) {
            put("sortOrder", "admin_sort_invalid")
        }
        if (kind == AdminKind.CHILD && form.parentId == null) put("parentId", "admin_parent_required")
        if (kind == AdminKind.AD && form.newImage == null && form.imageUrl == null) put("imageUrl", "admin_ad_image_required")
    }
}

private fun prefilled(kind: AdminKind, itemJson: String?, parentId: Long?): AdminItemFormState {
    val blank = AdminItemFormState(kind = kind, parentId = parentId)
    if (itemJson == null) return blank
    return runCatching {
        when (kind) {
            AdminKind.CATEGORY -> json().decodeFromString<ParentCategory>(itemJson).let {
                blank.copy(itemId = it.id, name = it.name, imageUrl = it.imageUrl, sortOrder = it.sortOrder.toString())
            }
            AdminKind.CHILD -> json().decodeFromString<ChildCategory>(itemJson).let {
                blank.copy(itemId = it.id, name = it.name, imageUrl = it.imageUrl, parentId = it.parentId)
            }
            AdminKind.TRADEMARK -> json().decodeFromString<Trademark>(itemJson).let {
                blank.copy(itemId = it.id, name = it.name, imageUrl = it.imageUrl)
            }
            AdminKind.AD -> json().decodeFromString<Ad>(itemJson).let {
                blank.copy(itemId = it.id, text = it.text.orEmpty(), imageUrl = it.imageUrl)
            }
        }
    }.getOrDefault(blank)
}
