package com.satisebika.hardware.feature.adminproducts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.AdminMediaRepository
import com.satisebika.hardware.core.domain.ProductRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.ProductDraft
import com.satisebika.hardware.core.model.ProductProblem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

enum class EditMode { NEW, EDIT, COPY }

data class ProductEditUiState(
    val mode: EditMode = EditMode.NEW,
    val loading: Boolean = true,
    val loadError: AdminError? = null,
    val draft: ProductDraft = ProductDraft(),
    val categories: List<Category> = emptyList(),
    /** Shown only after the first Save, so an empty form isn't covered in red. */
    val showProblems: Boolean = false,
    val uploading: Int = 0,
    val photoError: AdminError? = null,
    val droppedPhotos: Boolean = false,
    val saving: Boolean = false,
    val saveError: AdminError? = null,
    val saveDetail: String? = null,
    /** True once saved: the screen goes back to the list. */
    val done: Boolean = false,
    val canEdit: Boolean = false,
) {
    val problems: Set<ProductProblem> get() = ProductRules.problems(draft)
    val photosLeft: Int get() = (ProductRules.MAX_PHOTOS - draft.imageUrls.size - uploading).coerceAtLeast(0)
    fun shows(problem: ProductProblem) = showProblems && problem in problems
}

@HiltViewModel
class ProductEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AdminCatalogueRepository,
    private val media: AdminMediaRepository,
    private val auth: AdminAuthRepository,
) : ViewModel() {
    private val productId: String? = savedStateHandle.get<String>(ARG_ID)?.takeIf { it.isNotBlank() }
    private val copyOf: String? = savedStateHandle.get<String>(ARG_COPY_OF)?.takeIf { it.isNotBlank() }

    private val mutableState = MutableStateFlow(
        ProductEditUiState(
            mode = when {
                productId != null -> EditMode.EDIT
                copyOf != null -> EditMode.COPY
                else -> EditMode.NEW
            },
        ),
    )
    val state: StateFlow<ProductEditUiState> = mutableState.asStateFlow()

    /** Photos are added one at a time, in the order picked, so the list order is kept. */
    private val photoLock = Mutex()

    init {
        viewModelScope.launch {
            auth.session.collect { session ->
                val account = (session as? AdminSession.SignedIn)?.account
                mutableState.update { it.copy(canEdit = account?.can(Permissions.PRODUCTS_EDIT) == true) }
            }
        }
        load()
    }

    fun load() {
        mutableState.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            val categories = async { repository.categories() }
            val source = (productId ?: copyOf)?.let { repository.product(it) }
            val cats = categories.await()
            mutableState.update { state ->
                val failed = (source as? AdminResult.Failed)?.error ?: (cats as? AdminResult.Failed)?.error
                if (failed != null) return@update state.copy(loading = false, loadError = failed)
                val product = (source as? AdminResult.Ok)?.value
                val draft = when {
                    product == null -> state.draft
                    productId != null -> ProductRules.draftOf(product)
                    else -> ProductRules.duplicate(product)
                }
                state.copy(loading = false, categories = (cats as AdminResult.Ok).value, draft = draft)
            }
        }
    }

    fun edit(change: (ProductDraft) -> ProductDraft) = mutableState.update {
        it.copy(draft = clip(change(it.draft)), saveError = null, saveDetail = null)
    }

    /** Shrinks and uploads the picked photos in order. Extra photos past six are left out. */
    fun addPhotos(uris: List<String>) {
        if (uris.isEmpty()) return
        val take = uris.take(mutableState.value.photosLeft)
        mutableState.update {
            it.copy(uploading = it.uploading + take.size, photoError = null, droppedPhotos = take.size < uris.size)
        }
        viewModelScope.launch {
            photoLock.withLock {
                for (uri in take) {
                    val result = media.upload(uri, FOLDER)
                    mutableState.update { state ->
                        when (result) {
                            is AdminResult.Ok -> state.copy(
                                uploading = state.uploading - 1,
                                draft = state.draft.copy(imageUrls = state.draft.imageUrls + result.value),
                            )
                            is AdminResult.Failed -> state.copy(uploading = state.uploading - 1, photoError = result.error)
                        }
                    }
                }
            }
        }
    }

    fun removePhoto(index: Int) = edit { draft ->
        draft.copy(imageUrls = draft.imageUrls.filterIndexed { i, _ -> i != index })
    }

    /** Moves the photo at [index] to the front, where it becomes the main photo. */
    fun makeMain(index: Int) = edit { draft ->
        val urls = draft.imageUrls
        if (index !in urls.indices || index == 0) draft else draft.copy(imageUrls = listOf(urls[index]) + urls.filterIndexed { i, _ -> i != index })
    }

    fun save() {
        val current = mutableState.value
        if (current.saving || current.uploading > 0 || !current.canEdit) return
        if (current.problems.isNotEmpty()) {
            mutableState.update { it.copy(showProblems = true) }
            return
        }
        mutableState.update { it.copy(saving = true, showProblems = true, saveError = null, saveDetail = null) }
        viewModelScope.launch {
            val result = repository.saveProduct(current.draft)
            mutableState.update { state ->
                when (result) {
                    is AdminResult.Ok -> state.copy(saving = false, done = true, draft = ProductRules.draftOf(result.value))
                    is AdminResult.Failed -> state.copy(saving = false, saveError = result.error, saveDetail = result.detail)
                }
            }
        }
    }

    private fun clip(draft: ProductDraft) = draft.copy(
        nameBn = draft.nameBn.take(ProductRules.NAME_MAX),
        nameEn = draft.nameEn.take(ProductRules.NAME_MAX),
        descriptionBn = draft.descriptionBn.take(ProductRules.DESCRIPTION_MAX),
        descriptionEn = draft.descriptionEn.take(ProductRules.DESCRIPTION_MAX),
        brand = draft.brand.take(ProductRules.NAME_MAX),
        unitBn = draft.unitBn.take(UNIT_MAX),
        unitEn = draft.unitEn.take(UNIT_MAX),
        price = draft.price.take(PRICE_MAX),
        sortOrder = draft.sortOrder.filter(Char::isDigit).take(ORDER_MAX),
    )

    companion object {
        const val ARG_ID = "id"
        const val ARG_COPY_OF = "copyOf"
        const val FOLDER = "products"
        private const val UNIT_MAX = 30
        private const val PRICE_MAX = 16
        private const val ORDER_MAX = 5
    }
}
