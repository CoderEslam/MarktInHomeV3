package com.doubleclick.marktinhome.ui.user.screens.selling.editor

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.ColorOption
import com.doubleclick.domain.model.catalog.ColorRequest
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductRequest
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.domain.model.group.PostMediaType
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.usecase.SellerUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminCatalogUpdates
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.mediaProblem
import com.doubleclick.marktinhome.ui.user.screens.groups.post.EditorMedia
import com.doubleclick.marktinhome.ui.user.screens.groups.uploadFile
import com.doubleclick.marktinhome.ui.user.screens.selling.PRODUCT_GONE_KEY
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductUpdates
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.round

/**
 * Creates a product, or edits [editedProduct] (my own). The same flow as the post editor: nothing is
 * sent before Save; then the picked photos are uploaded one by one, in order, and the product is
 * created (or updated) with their URLs. A failed upload stops there with everything kept: the photos
 * already uploaded keep their URLs, and Save again goes on from the one that failed. The saved
 * product reaches My products and its page through [ProductUpdates].
 */
class ProductEditorViewModel(
    private val sellerUseCase: SellerUseCase,
    private val catalogUseCase: CatalogUseCase,
    private val uploadUseCase: UploadUseCase,
    private val editedProduct: ProductDetail?
) : BaseViewModel<ProductEditorState, ProductEditorEvent>(initialState(editedProduct)) {

    // Set before `launch`: a second tap right behind the first one must see it (Voyager's
    // screenModelScope is not immediate), and it keeps one product per tap.
    private var saving = false
    private var discarded = false
    private var loadingOptions = false
    private var nextId = currentState.photos.size.toLong() + 1
    // The photos picked in this editor (still there), uploaded or not: "Uploading 2 of 3" counts them all.
    private val pickedIds = mutableSetOf<Long>()

    override val state = stateOnStart {
        if (currentState.categories.isEmpty() && currentState.optionsError.isEmpty()) loadOptions()
    }

    init {
        // An admin saved a category or trademark: the dropdowns show it (the form stays as it is).
        screenModelScope.launch {
            AdminCatalogUpdates.events.collect { loadOptions(quiet = true) }
        }
    }

    override fun onEvent(event: ProductEditorEvent) {
        when (event) {
            is ProductEditorEvent.AddPhotos -> addPhotos(event.photos)
            is ProductEditorEvent.RemovePhoto -> if (!saving) {
                pickedIds -= event.id
                updateState { it.copy(photos = it.photos.filterNot { photo -> photo.id == event.id }) }
            }
            is ProductEditorEvent.MovePhotoLeft -> if (!saving) movePhotoLeft(event.id)
            is ProductEditorEvent.NameChanged -> edit("name") { it.copy(name = event.text) }
            is ProductEditorEvent.PriceChanged -> edit("price") { it.copy(price = event.text) }
            is ProductEditorEvent.LastPriceChanged -> edit("lastPrice") { it.copy(lastPrice = event.text) }
            is ProductEditorEvent.ConditionChanged -> edit("condition") { it.copy(condition = event.condition) }
            is ProductEditorEvent.SelectParentCategory -> edit("childCategoryId") {
                // A sub-category of another parent no longer fits.
                val children = it.categories.firstOrNull { parent -> parent.id == event.id }?.children.orEmpty()
                val child = it.childCategoryId?.takeIf { id -> children.any { c -> c.id == id } }
                it.copy(parentCategoryId = event.id, childCategoryId = child)
            }
            is ProductEditorEvent.SelectChildCategory -> edit("childCategoryId") { it.copy(childCategoryId = event.id) }
            is ProductEditorEvent.SelectTrademark -> edit("trademarkId") { it.copy(trademarkId = event.id) }
            is ProductEditorEvent.AddColor -> {
                val name = event.name.trim()
                edit("colors") {
                    if (name.isEmpty() || it.colors.any { c -> c.name.equals(name, ignoreCase = true) }) it
                    else it.copy(colors = it.colors + ColorOption(name, event.hex))
                }
            }
            is ProductEditorEvent.RemoveColor -> edit("colors") { it.copy(colors = it.colors.filterNot { c -> c.name == event.name }) }
            is ProductEditorEvent.AddSize -> edit("sizes") { it.copy(sizes = it.sizes.withChip(event.text)) }
            is ProductEditorEvent.RemoveSize -> edit("sizes") { it.copy(sizes = it.sizes - event.text) }
            // Keywords are saved joined by ",": a comma inside a chip would split it in two on reload, so it is a space.
            is ProductEditorEvent.AddKeyword -> edit("keywords") { it.copy(keywords = it.keywords.withChip(event.text.replace(COMMAS_AND_SPACES, " "))) }
            is ProductEditorEvent.RemoveKeyword -> edit("keywords") { it.copy(keywords = it.keywords - event.text) }
            is ProductEditorEvent.DescriptionChanged -> edit("descriptionHtml") { it.copy(descriptionHtml = event.html) }
            ProductEditorEvent.RetryOptions -> loadOptions()
            ProductEditorEvent.Save -> save()
            ProductEditorEvent.Discard -> discarded = true
            // The images picker is shared with the post editor: its photo limit speaks of a product here.
            is ProductEditorEvent.Message -> updateState {
                it.copy(message = if (event.message == "post_too_many_photos") "product_too_many_photos" else event.message)
            }
        }
    }

    /** A change to the form (ignored while saving) clears the error under its [field]. */
    private fun edit(field: String, change: (ProductEditorState) -> ProductEditorState) {
        if (saving) return
        updateState { change(it).copy(fieldErrors = it.fieldErrors - field) }
    }

    /** Adds the photos that fit (at most [PRODUCT_MAX_PHOTOS]); the rest are refused with a message. */
    private fun addPhotos(photos: List<PickedImage>) {
        if (saving || photos.isEmpty()) return
        val accepted = photos.filter { mediaProblem(MessageType.IMAGE, it.mimeType, it.bytes.size) == null }
        val problem = photos.firstNotNullOfOrNull { mediaProblem(MessageType.IMAGE, it.mimeType, it.bytes.size) }
        val fitting = accepted.take(currentState.photosLeft)
        val message = problem ?: "product_too_many_photos".takeIf { fitting.size < accepted.size }
        val added = fitting.map { EditorMedia.Local(nextId++, it.bytes, it.fileName, it.mimeType, PostMediaType.IMAGE) }
        pickedIds += added.map { it.id }
        updateState {
            it.copy(photos = it.photos + added, message = message ?: it.message, fieldErrors = it.fieldErrors - "images")
        }
    }

    private fun movePhotoLeft(id: Long) {
        updateState {
            val index = it.photos.indexOfFirst { photo -> photo.id == id }
            if (index <= 0) it
            else it.copy(photos = it.photos.toMutableList().apply { add(index - 1, removeAt(index)) })
        }
    }

    /** The parent categories (with their sub-categories) and the trademarks, for the dropdowns. */
    private fun loadOptions(quiet: Boolean = false) {
        if (loadingOptions) return
        loadingOptions = true
        if (!quiet) updateState { it.copy(isLoadingOptions = true, optionsError = "") }
        screenModelScope.launch {
            try {
                var failure: String? = null
                catalogUseCase.getCategories { response ->
                    when (response) {
                        is RequestState.Success -> updateState { it.copy(categories = response.data.data.orEmpty()) }
                        is RequestState.Error -> failure = response.message.screenErrorKey()
                        else -> Unit
                    }
                }
                if (failure == null) {
                    catalogUseCase.getTrademarks { response ->
                        when (response) {
                            is RequestState.Success -> updateState { it.copy(trademarks = response.data.data.orEmpty()) }
                            is RequestState.Error -> failure = response.message.screenErrorKey()
                            else -> Unit
                        }
                    }
                }
                // A quiet reload that fails keeps the lists and the form on screen.
                updateState { it.copy(isLoadingOptions = false, optionsError = if (quiet && it.categories.isNotEmpty()) "" else failure.orEmpty()) }
            } finally {
                loadingOptions = false
            }
        }
    }

    /** The app's own checks before anything is sent: a photo, a name, a sub-category and a price. */
    private fun problems(state: ProductEditorState): Map<String, String> = buildMap {
        if (state.photos.isEmpty()) put("images", "product_photos_needed")
        if (state.name.isBlank()) put("name", "product_name_needed")
        if (state.childCategoryId == null) put("childCategoryId", "product_category_needed")
        if (parseMoney(state.price) == null) put("price", "product_price_needed")
        if (state.lastPrice.isNotBlank() && parseMoney(state.lastPrice) == null) put("lastPrice", "product_price_needed")
    }

    private fun save() {
        if (saving || currentState.savedProductId != null || currentState.isGone) return
        val problems = problems(currentState)
        if (problems.isNotEmpty()) {
            updateState { it.copy(fieldErrors = problems) }
            return
        }
        saving = true
        discarded = false
        val alreadyUploaded = currentState.photos.count { it is EditorMedia.Remote && it.id in pickedIds }
        updateState {
            it.copy(isSaving = true, uploaded = alreadyUploaded, toUpload = pickedIds.size, message = "", fieldErrors = emptyMap())
        }
        screenModelScope.launch {
            // Leaving the screen does not cancel a save the user asked for (Discard stops it before it is sent).
            withContext(NonCancellable) {
                try {
                    while (true) {
                        if (discarded) return@withContext
                        // Read from the state each time: once a photo is uploaded nothing holds its bytes any more.
                        val photo = currentState.photos.firstNotNullOfOrNull { it as? EditorMedia.Local } ?: break
                        val url = uploadUseCase.uploadFile(photo.bytes, photo.fileName, photo.mimeType) { message ->
                            updateState { it.copy(message = message) }
                        } ?: return@withContext
                        // Uploaded: from now on only its URL is kept, so Save again never uploads it twice.
                        updateState {
                            it.copy(
                                photos = it.photos.map { item -> if (item.id == photo.id) EditorMedia.Remote(photo.id, url, photo.type) else item },
                                uploaded = it.uploaded + 1
                            )
                        }
                    }
                    if (discarded) return@withContext
                    send()
                } finally {
                    saving = false
                    updateState { it.copy(isSaving = false, requestSent = false) }
                }
            }
        }
    }

    /** `POST products` or `PUT products/{id}` with every photo uploaded, in the editor's order. */
    private suspend fun send() {
        val request = currentState.toRequest()
        updateState { it.copy(requestSent = true) }
        val answer: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit = { response ->
            when (response) {
                is RequestState.Success -> {
                    val saved = response.data.data
                    if (saved == null || saved.id == 0L) {
                        updateState { it.copy(message = GENERIC_ERROR_KEY) }
                    } else {
                        ProductUpdates.saved(saved, isNew = editedProduct == null)
                        updateState { it.copy(savedProductId = saved.id) }
                    }
                }
                is RequestState.Error -> {
                    val edited = editedProduct
                    if (response.code == StatusCode.NotFound && edited != null) {
                        // Deleted meanwhile: My products and its page let it go too, and the editor closes.
                        ProductUpdates.deleted(edited.id)
                        updateState { it.copy(message = PRODUCT_GONE_KEY, isGone = true) }
                    } else {
                        val display = response.onFormFields().toErrorDisplay(PRODUCT_FORM_FIELDS)
                        updateState {
                            it.copy(
                                message = display.message.takeIf { m -> m.isNotEmpty() }?.screenErrorKey().orEmpty(),
                                fieldErrors = display.fieldErrors
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
        val edited = editedProduct
        if (edited != null) sellerUseCase.updateProduct(edited.id, request, answer)
        else sellerUseCase.createProduct(request, answer)
    }

    private fun ProductEditorState.toRequest() = ProductRequest(
        name = name.trim(),
        descriptionHtml = descriptionHtml.takeIf { it.isNotBlank() },
        price = parseMoney(price) ?: 0.0,
        lastPrice = parseMoney(lastPrice),
        condition = condition,
        childCategoryId = childCategoryId ?: 0,
        trademarkId = trademarkId,
        images = photos.filterIsInstance<EditorMedia.Remote>().map { it.url },
        colors = colors.map { ColorRequest(it.name, it.hex) },
        sizes = sizes,
        keywords = keywords.joinToString(",").ifEmpty { null }
    )

    companion object {
        /** The form fields a 422 on a product can name and the editor shows under them. */
        private val PRODUCT_FORM_FIELDS = setOf(
            "images", "name", "price", "lastPrice", "condition", "childCategoryId",
            "trademarkId", "colors", "sizes", "keywords", "descriptionHtml"
        )

        private fun initialState(product: ProductDetail?): ProductEditorState {
            if (product == null) return ProductEditorState()
            val photos = product.images.mapIndexed { index, url -> EditorMedia.Remote(index.toLong() + 1, url, PostMediaType.IMAGE) }
            val state = ProductEditorState(
                photos = photos,
                name = product.name,
                price = moneyText(product.price),
                lastPrice = if (product.lastPrice > 0) moneyText(product.lastPrice) else "",
                condition = product.condition.ifEmpty { PRODUCT_CONDITION_NEW },
                parentCategoryId = product.parentCategory.id.takeIf { it > 0 },
                childCategoryId = product.childCategory.id.takeIf { it > 0 },
                trademarkId = product.trademark?.id?.takeIf { it > 0 },
                colors = product.colors,
                sizes = product.sizes,
                keywords = product.keywords.orEmpty().split(',').fold(emptyList()) { chips, word -> chips.withChip(word) },
                descriptionHtml = product.descriptionHtml.orEmpty(),
                isEditing = true
            )
            return state.copy(original = state.draft)
        }
    }
}

/** A 422 names nested entries (`colors[1].hex`, `sizes[0]`): each goes under its form field (`colors`, `sizes`). */
private fun RequestState.Error.onFormFields(): RequestState.Error {
    val byField = LinkedHashMap<String, List<String>>()
    fieldErrors.forEach { (key, messages) ->
        val field = key.substringBefore('[').substringBefore('.')
        byField[field] = byField[field].orEmpty() + messages
    }
    return copy(fieldErrors = byField)
}

/** Adds a size or keyword chip; empty text and one already there (in any case) are ignored. */
private fun List<String>.withChip(text: String): List<String> {
    val chip = text.trim()
    return if (chip.isEmpty() || any { it.equals(chip, ignoreCase = true) }) this else this + chip
}

/** A typed price as money (rounded to cents), or null when it is not a number. */
internal fun parseMoney(text: String): Double? {
    val value = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (!value.isFinite()) return null
    return round(value * 100) / 100
}

/** A price as the seller would type it: `80`, `10.5`. */
private fun moneyText(value: Double): String =
    if (value == round(value)) value.toLong().toString() else value.toString()

private val COMMAS_AND_SPACES = Regex("[,\\s]+")
