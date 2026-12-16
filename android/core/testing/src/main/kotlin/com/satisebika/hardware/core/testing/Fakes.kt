package com.satisebika.hardware.core.testing

import com.satisebika.hardware.core.analytics.AnalyticsEvent
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AppInfo
import com.satisebika.hardware.core.domain.FeatureFlagRepository
import com.satisebika.hardware.core.domain.UserPreferencesRepository
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.FeatureFlag
import com.satisebika.hardware.core.model.FeatureFlags
import com.satisebika.hardware.core.model.ThemeMode
import com.satisebika.hardware.core.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.Instant
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminDashboardRepository
import com.satisebika.hardware.core.domain.AdminEnquiryRepository
import com.satisebika.hardware.core.domain.CatalogueRepository
import com.satisebika.hardware.core.domain.CatalogueSync
import com.satisebika.hardware.core.domain.EnquiryRepository
import com.satisebika.hardware.core.domain.SyncState
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminEnquiry
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.DashboardStats
import com.satisebika.hardware.core.model.Enquiry
import com.satisebika.hardware.core.model.EnquiryFilter
import com.satisebika.hardware.core.model.EnquiryStatus
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.SignInError
import com.satisebika.hardware.core.model.SignInResult
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.AdminMediaRepository
import com.satisebika.hardware.core.domain.ProductRules
import com.satisebika.hardware.core.model.CategoryDraft
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.ProductDraft
import com.satisebika.hardware.core.model.StockStatus

/** Swaps Dispatchers.Main for a test dispatcher so view-models can be tested on the JVM. */
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

class FakeUserPreferencesRepository(initial: UserPreferences = UserPreferences()) : UserPreferencesRepository {
    val state = MutableStateFlow(initial)
    override val preferences = state
    override suspend fun setLanguage(language: AppLanguage) = state.update { it.copy(language = language) }
    override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
    override suspend fun setNotificationsEnabled(enabled: Boolean) = state.update { it.copy(notificationsEnabled = enabled) }
}

class FakeFeatureFlagRepository(vararg enabledKeys: String) : FeatureFlagRepository {
    val state = MutableStateFlow(FeatureFlags(enabledKeys.associateWith { FeatureFlag(it, enabled = true) }))
    override fun observeFlags() = state
}

class FakeAppInfo(
    override val versionCode: Int = 1,
    override val versionName: String = "test",
    override val isDebug: Boolean = true,
) : AppInfo

class FakeClock(var instant: Instant) : AppClock {
    override fun now(): Instant = instant
}

class RecordingAnalyticsTracker : AnalyticsTracker {
    val events = mutableListOf<AnalyticsEvent>()
    override fun log(event: AnalyticsEvent) {
        events += event
    }
}

class FakeCatalogueRepository(
    categories: List<Category> = emptyList(),
    products: List<Product> = emptyList(),
) : CatalogueRepository {
    val categories = MutableStateFlow(categories)
    val products = MutableStateFlow(products)
    override fun observeCategories() = categories
    override fun observeProducts() = products
    override fun observeProduct(id: String) =
        kotlinx.coroutines.flow.flowOf(products.value.firstOrNull { it.id == id })
}

class FakeCatalogueSync(configured: Boolean = true) : CatalogueSync {
    val mutableState = MutableStateFlow(SyncState(remoteConfigured = configured))
    override val state = mutableState
    var refreshCount = 0
        private set
    override suspend fun refresh() {
        refreshCount++
    }
    override suspend fun refreshIfStale(maxAgeMillis: Long) = refresh()
}

/** Keeps submitted enquiries in memory; [online] decides whether they count as sent. */
class FakeEnquiryRepository(var online: Boolean = true) : EnquiryRepository {
    val submitted = mutableListOf<Enquiry>()
    val waiting = MutableStateFlow(0)
    var sendRequests = 0

    override suspend fun submit(enquiry: Enquiry): Boolean {
        submitted += enquiry
        if (!online) waiting.update { it + 1 }
        return online
    }

    override fun observeWaitingCount() = waiting

    override fun requestSend() {
        sendRequests++
    }
}

/** Admin sign-in without a server: [accounts] maps email to account, every password but "wrong" works. */
class FakeAdminAuthRepository(
    private val accounts: Map<String, AdminAccount> = emptyMap(),
    initial: AdminSession = AdminSession.SignedOut,
) : AdminAuthRepository {
    val state = MutableStateFlow(initial)
    override val session = state
    var nextError: SignInError? = null
    var refreshCount = 0
        private set
    val attempts = mutableListOf<Pair<String, String>>()

    override suspend fun signIn(email: String, password: String): SignInResult {
        attempts += email to password
        nextError?.let { return SignInResult.Failure(it) }
        val account = accounts[email.trim().lowercase()]
            ?: return SignInResult.Failure(SignInError.NOT_ADMIN)
        if (password == "wrong") {
            return SignInResult.Failure(SignInError.WRONG_DETAILS)
        }
        state.value = AdminSession.SignedIn(account)
        return SignInResult.Success(account)
    }

    override suspend fun signOut() {
        state.value = AdminSession.SignedOut
    }

    override suspend fun refreshAccount() {
        refreshCount++
    }

    override suspend fun accessToken(): String? =
        if (state.value is AdminSession.SignedIn) "token" else null
}


/** Dashboard numbers for admin tests. Set [result] to make the next load fail. */
class FakeAdminDashboardRepository(
    var result: AdminResult<DashboardStats> =
        AdminResult.Ok(SAMPLE_DASHBOARD),
) : AdminDashboardRepository {
    var loads = 0
        private set

    override suspend fun load(): AdminResult<DashboardStats> = result.also { loads++ }

    companion object {
        val SAMPLE_DASHBOARD = DashboardStats(
            enquiriesToday = 2,
            enquiriesWeek = 9,
            enquiriesNew = 3,
            enquiriesContacted = 4,
            enquiriesClosedWeek = 2,
            productsActive = 40,
            productsLow = 3,
            productsOut = 1,
            topEnquired = listOf("UltraTech Cement" to 5),
        )
    }
}

/** An in-memory enquiries inbox. [failNext] makes the next call fail with that error. */
class FakeAdminEnquiryRepository(
    initial: List<AdminEnquiry> = emptyList(),
) : AdminEnquiryRepository {
    val items = initial.toMutableList()
    var failNext: AdminError? = null
    val filters = mutableListOf<EnquiryFilter>()

    private fun <T> answer(value: () -> T): AdminResult<T> {
        val error = failNext
        failNext = null
        return if (error != null) AdminResult.Failed(error)
        else AdminResult.Ok(value())
    }

    override suspend fun list(filter: EnquiryFilter): AdminResult<List<AdminEnquiry>> = answer {
        filters += filter
        items.filter { filter.status == null || it.status == filter.status }.sortedByDescending { it.createdAt }
    }

    override suspend fun setStatus(id: String, status: EnquiryStatus): AdminResult<Unit> = answer {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) items[index] = items[index].copy(status = status)
        Unit
    }

    override suspend fun setNote(id: String, note: String): AdminResult<Unit> = answer {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) items[index] = items[index].copy(internalNote = note.trim().ifBlank { null })
        Unit
    }
}

/**
 * In-memory products and categories for the admin screens. [failures] makes the next call of
 * that name fail once: "products", "product", "saveProduct", "status", "stock", "categories",
 * "saveCategory", "reorder", "hidden".
 */
class FakeAdminCatalogueRepository(
    products: List<Product> = emptyList(),
    categories: List<Category> = emptyList(),
) : AdminCatalogueRepository {
    val products = products.toMutableList()
    val categories = categories.toMutableList()
    val failures = mutableMapOf<String, AdminError>()
    val savedDrafts = mutableListOf<ProductDraft>()
    val stockCalls = mutableListOf<Pair<Set<String>, StockStatus>>()
    val reorders = mutableListOf<List<String>>()
    private var nextId = 1

    private fun <T> answer(name: String, value: () -> T): AdminResult<T> {
        failures.remove(name)?.let { return AdminResult.Failed(it) }
        return AdminResult.Ok(value())
    }

    override suspend fun products(): AdminResult<List<Product>> = answer("products") { products.sortedBy { it.sortOrder } }

    override suspend fun product(id: String): AdminResult<Product> {
        failures.remove("product")?.let { return AdminResult.Failed(it) }
        return products.firstOrNull { it.id == id }?.let { AdminResult.Ok(it) } ?: AdminResult.Failed(AdminError.NOT_ALLOWED)
    }

    override suspend fun saveProduct(draft: ProductDraft): AdminResult<Product> = answer("saveProduct") {
        savedDrafts += draft
        val id = draft.id ?: "new-${nextId++}"
        val old = products.firstOrNull { it.id == id }
        val product = Product(
            id = id,
            name = LocalizedText(draft.nameBn.trim(), draft.nameEn.trim()),
            description = LocalizedText(draft.descriptionBn.trim(), draft.descriptionEn.trim()),
            categoryId = draft.categoryId,
            brand = draft.brand.trim().ifBlank { null },
            unit = LocalizedText(draft.unitBn.trim(), draft.unitEn.trim()),
            price = ProductRules.parsePrice(draft.price).getOrNull(),
            showPrice = draft.showPrice,
            stock = draft.stock,
            featured = draft.featured,
            sortOrder = ProductRules.parseOrder(draft.sortOrder) ?: 0,
            imageUrls = draft.imageUrls,
            status = old?.status ?: ContentStatus.ACTIVE,
        )
        if (old == null) products += product else products[products.indexOf(old)] = product
        product
    }

    override suspend fun setProductStatus(id: String, status: ContentStatus): AdminResult<Unit> = answer("status") {
        products.replaceAll { if (it.id == id) it.copy(status = status) else it }
    }

    override suspend fun setStock(ids: Collection<String>, stock: StockStatus): AdminResult<Unit> = answer("stock") {
        stockCalls += ids.toSet() to stock
        products.replaceAll { if (it.id in ids) it.copy(stock = stock) else it }
    }

    override suspend fun categories(): AdminResult<List<Category>> = answer("categories") { categories.sortedBy { it.sortOrder } }

    override suspend fun saveCategory(draft: CategoryDraft): AdminResult<Category> = answer("saveCategory") {
        val id = draft.id ?: "cat-${nextId++}"
        val old = categories.firstOrNull { it.id == id }
        val category = Category(
            id = id,
            name = LocalizedText(draft.nameBn.trim(), draft.nameEn.trim()),
            iconUrl = draft.iconUrl,
            sortOrder = old?.sortOrder ?: ((categories.maxOfOrNull { it.sortOrder } ?: 0) + 10),
            hidden = draft.hidden,
        )
        if (old == null) categories += category else categories[categories.indexOf(old)] = category
        category
    }

    override suspend fun reorderCategories(orderedIds: List<String>): AdminResult<Unit> = answer("reorder") {
        reorders += orderedIds
        categories.replaceAll { category -> category.copy(sortOrder = (orderedIds.indexOf(category.id) + 1) * 10) }
    }

    override suspend fun setCategoryHidden(id: String, hidden: Boolean): AdminResult<Unit> = answer("hidden") {
        categories.replaceAll { if (it.id == id) it.copy(hidden = hidden) else it }
    }
}

/** Pretends to upload photos. Each upload returns a new address; [failNext] fails the next one. */
class FakeAdminMediaRepository : AdminMediaRepository {
    val uploads = mutableListOf<Pair<String, String>>()
    var failNext: AdminError? = null

    override suspend fun upload(uri: String, folder: String): AdminResult<String> {
        failNext?.let {
            failNext = null
            return AdminResult.Failed(it)
        }
        uploads += uri to folder
        return AdminResult.Ok("https://media.test/$folder/${uploads.size}.jpg")
    }
}
