package com.satisebika.hardware.core.testing

import com.satisebika.hardware.core.domain.EnquiryListCodec
import com.satisebika.hardware.core.domain.EnquiryListItem
import com.satisebika.hardware.core.domain.EnquiryListRepository

import com.satisebika.hardware.core.model.StoreSettingsDraft
import com.satisebika.hardware.core.model.StoreSettings
import com.satisebika.hardware.core.domain.AdminSettingsRepository
import com.satisebika.hardware.core.domain.AdminFeaturesRepository
import com.satisebika.hardware.core.domain.SettingsRules
import com.satisebika.hardware.core.model.Shift
import java.time.LocalDate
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
import com.satisebika.hardware.core.domain.AdminContentRepository
import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.BannerDraft
import com.satisebika.hardware.core.model.LinkType
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.NoticeDraft

/** Swaps Dispatchers.Main for a test dispatcher so view-models can be tested on the JVM. */
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

class FakeUserPreferencesRepository(initial: UserPreferences = UserPreferences()) : UserPreferencesRepository {
    val state = MutableStateFlow(initial)
    override val preferences = state
    override suspend fun setLanguage(language: AppLanguage) = state.update { it.copy(language = language, languageChosen = true) }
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

/** The enquiry list in memory. */
class FakeEnquiryListRepository(initial: List<EnquiryListItem> = emptyList()) : EnquiryListRepository {
    val state = MutableStateFlow(initial)
    override val items = state
    override suspend fun add(productId: String, quantity: Int) = state.update { EnquiryListCodec.add(it, productId, quantity) }
    override suspend fun setQuantity(productId: String, quantity: Int) =
        state.update { EnquiryListCodec.setQuantity(it, productId, quantity) }
    override suspend fun clear() = state.update { emptyList() }
}

/** The shop's settings in memory, with this shop's real phone numbers by default. */
class FakeStoreSettingsRepository(
    initial: StoreSettings = StoreSettings(
        name = com.satisebika.hardware.core.model.LocalizedText("সতীসেবিকা হার্ডওয়্যার", "Satisebika Hardware"),
        tagline = com.satisebika.hardware.core.model.LocalizedText.Empty,
        address = com.satisebika.hardware.core.model.LocalizedText("বিক্রমপুর, সিমলাপাল, বাঁকুড়া", "Bikrampur, Simlapal, Bankura"),
        phone = "+918967547402",
        whatsapp = "+918967547402",
        weeklyHours = emptyMap(),
    ),
) : com.satisebika.hardware.core.domain.StoreSettingsRepository {
    val state = MutableStateFlow(initial)
    override fun observeSettings() = state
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

    override suspend fun signIn(login: String, password: String): SignInResult {
        attempts += login to password
        nextError?.let { return SignInResult.Failure(it) }
        val account = accounts[login.trim().lowercase()]
            ?: return SignInResult.Failure(SignInError.NOT_ADMIN)
        if (password == "wrong") {
            return SignInResult.Failure(SignInError.WRONG_DETAILS)
        }
        state.value = AdminSession.SignedIn(account)
        return SignInResult.Success(account)
    }

    var nextCreateLogin = com.satisebika.hardware.core.model.CreateLoginResult.READY
    val created = mutableListOf<String>()
    val createdCodes = mutableListOf<String>()

    override suspend fun createLogin(login: String, code: String, password: String): com.satisebika.hardware.core.model.CreateLoginResult {
        created += login
        createdCodes += code
        return nextCreateLogin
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

    var resetResult: AdminResult<Unit> = AdminResult.Ok(Unit)
    var resets = 0
        private set

    override suspend fun resetDemo(): AdminResult<Unit> = resetResult.also { resets++ }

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

/**
 * Banners and notices kept in memory. [failures] makes the next call with that key fail once:
 * "banners", "saveBanner", "bannerActive", "reorder", "deleteBanner", "notices", "saveNotice",
 * "noticeActive", "deleteNotice".
 */
class FakeAdminContentRepository(
    banners: List<Banner> = emptyList(),
    notices: List<Notice> = emptyList(),
) : AdminContentRepository {
    val banners = banners.toMutableList()
    val notices = notices.toMutableList()
    val failures = mutableMapOf<String, AdminError>()
    val savedBanners = mutableListOf<BannerDraft>()
    val savedNotices = mutableListOf<NoticeDraft>()
    val reorders = mutableListOf<List<String>>()
    private var nextId = 1

    private fun fail(key: String): AdminResult.Failed? = failures.remove(key)?.let { AdminResult.Failed(it) }

    override suspend fun banners(): AdminResult<List<Banner>> =
        fail("banners") ?: AdminResult.Ok(banners.sortedBy { it.sortOrder })

    override suspend fun saveBanner(draft: BannerDraft): AdminResult<Banner> {
        fail("saveBanner")?.let { return it }
        savedBanners += draft
        val existing = banners.firstOrNull { it.id == draft.id }
        val banner = Banner(
            id = draft.id ?: "banner-${nextId++}",
            imageUrl = draft.imageUrl.orEmpty(),
            headline = LocalizedText(draft.headlineBn.trim(), draft.headlineEn.trim()),
            linkType = if (draft.linkId == null) LinkType.NONE else draft.linkType,
            linkId = draft.linkId.takeIf { draft.linkType != LinkType.NONE },
            startAt = draft.startDate?.let { ContentRules.startOf(it) },
            endAt = draft.endDate?.let { ContentRules.endAfter(it) },
            sortOrder = existing?.sortOrder ?: ((banners.maxOfOrNull { it.sortOrder } ?: 0) + 10),
            active = draft.active,
        )
        if (existing == null) banners += banner else banners[banners.indexOf(existing)] = banner
        return AdminResult.Ok(banner)
    }

    override suspend fun setBannerActive(id: String, active: Boolean): AdminResult<Unit> {
        fail("bannerActive")?.let { return it }
        val index = banners.indexOfFirst { it.id == id }
        if (index < 0) return AdminResult.Failed(AdminError.NOT_ALLOWED)
        banners[index] = banners[index].copy(active = active)
        return AdminResult.Ok(Unit)
    }

    override suspend fun reorderBanners(orderedIds: List<String>): AdminResult<Unit> {
        fail("reorder")?.let { return it }
        reorders += orderedIds
        orderedIds.forEachIndexed { index, id ->
            val at = banners.indexOfFirst { it.id == id }
            if (at >= 0) banners[at] = banners[at].copy(sortOrder = (index + 1) * 10)
        }
        return AdminResult.Ok(Unit)
    }

    override suspend fun deleteBanner(id: String): AdminResult<Unit> {
        fail("deleteBanner")?.let { return it }
        return if (banners.removeAll { it.id == id }) AdminResult.Ok(Unit) else AdminResult.Failed(AdminError.NOT_ALLOWED)
    }

    override suspend fun notices(): AdminResult<List<Notice>> = fail("notices") ?: AdminResult.Ok(notices.toList())

    override suspend fun saveNotice(draft: NoticeDraft): AdminResult<Notice> {
        fail("saveNotice")?.let { return it }
        savedNotices += draft
        val notice = Notice(
            id = draft.id ?: "notice-${nextId++}",
            text = LocalizedText(draft.textBn.trim(), draft.textEn.trim()),
            style = draft.style,
            startAt = draft.startDate?.let { ContentRules.startOf(it) },
            endAt = draft.endDate?.let { ContentRules.endAfter(it) },
            active = draft.active,
        )
        val index = notices.indexOfFirst { it.id == notice.id }
        if (index < 0) notices.add(0, notice) else notices[index] = notice
        return AdminResult.Ok(notice)
    }

    override suspend fun setNoticeActive(id: String, active: Boolean): AdminResult<Unit> {
        fail("noticeActive")?.let { return it }
        val index = notices.indexOfFirst { it.id == id }
        if (index < 0) return AdminResult.Failed(AdminError.NOT_ALLOWED)
        notices[index] = notices[index].copy(active = active)
        return AdminResult.Ok(Unit)
    }

    override suspend fun deleteNotice(id: String): AdminResult<Unit> {
        fail("deleteNotice")?.let { return it }
        return if (notices.removeAll { it.id == id }) AdminResult.Ok(Unit) else AdminResult.Failed(AdminError.NOT_ALLOWED)
    }
}

class FakeAdminSettingsRepository(initial: StoreSettings) :
    AdminSettingsRepository {
    var current = initial
    val failures = mutableMapOf<String, AdminError>()
    val saved = mutableListOf<StoreSettingsDraft>()
    val closedTodayCalls = mutableListOf<LocalDate?>()

    private fun fail(key: String): AdminResult.Failed? = failures.remove(key)?.let { AdminResult.Failed(it) }

    override suspend fun settings(): AdminResult<StoreSettings> =
        fail("settings") ?: AdminResult.Ok(current)

    override suspend fun save(draft: StoreSettingsDraft): AdminResult<StoreSettings> {
        fail("save")?.let { return it }
        saved += draft
        current = current.copy(
            name = LocalizedText(draft.nameBn.trim(), draft.nameEn.trim()),
            tagline = LocalizedText(draft.taglineBn.trim(), draft.taglineEn.trim()),
            address = LocalizedText(draft.addressBn.trim(), draft.addressEn.trim()),
            phone = SettingsRules.normalisePhone(draft.phone) ?: draft.phone,
            whatsapp = SettingsRules.normalisePhone(draft.whatsapp) ?: draft.whatsapp,
            weeklyHours = draft.weeklyHours.mapValues { (_, shifts) ->
                shifts.sortedBy { it.start }.map { Shift(it.start, it.end) }
            },
            holidays = draft.holidays.toSet(),
            logoUrl = draft.logoUrl,
            defaultLanguage = draft.defaultLanguage,
            theme = draft.theme,
        )
        return AdminResult.Ok(current)
    }

    override suspend fun setClosedToday(date: LocalDate?): AdminResult<Unit> {
        fail("closedToday")?.let { return it }
        closedTodayCalls += date
        current = current.copy(closedTodayDate = date)
        return AdminResult.Ok(Unit)
    }
}

class FakeAdminFeaturesRepository(flags: List<FeatureFlag>) : AdminFeaturesRepository {
    val flags = flags.toMutableList()
    val failures = mutableMapOf<String, AdminError>()

    private fun fail(key: String): AdminResult.Failed? = failures.remove(key)?.let { AdminResult.Failed(it) }

    override suspend fun flags(): AdminResult<List<FeatureFlag>> = fail("flags") ?: AdminResult.Ok(flags.toList())

    override suspend fun setEnabled(key: String, enabled: Boolean): AdminResult<Unit> {
        fail("setEnabled")?.let { return it }
        val index = flags.indexOfFirst { it.key == key }
        if (index < 0) return AdminResult.Failed(AdminError.NOT_ALLOWED)
        flags[index] = flags[index].copy(enabled = enabled)
        return AdminResult.Ok(Unit)
    }
}

/** Staff, invites and roles for admin tests. Put an operation's name in [failures] to make it fail. */
class FakeAdminStaffRepository(
    members: List<com.satisebika.hardware.core.model.StaffMember> = emptyList(),
    roles: List<com.satisebika.hardware.core.model.StaffRole> = emptyList(),
    invites: List<com.satisebika.hardware.core.model.StaffInvite> = emptyList(),
) : com.satisebika.hardware.core.domain.AdminStaffRepository {
    val members = members.toMutableList()
    val roles = roles.toMutableList()
    val invites = invites.toMutableList()
    val failures = mutableMapOf<String, AdminError>()

    /** Emails that already have a confirmed login, so adding them makes them staff at once. */
    val confirmedLogins = mutableSetOf<String>()

    private fun fail(op: String): AdminResult.Failed? = failures[op]?.let { AdminResult.Failed(it) }

    override suspend fun directory(): AdminResult<com.satisebika.hardware.core.model.StaffDirectory> =
        fail("directory") ?: AdminResult.Ok(com.satisebika.hardware.core.model.StaffDirectory(members.toList(), invites.toList()))

    override suspend fun roles(): AdminResult<List<com.satisebika.hardware.core.model.StaffRole>> = fail("roles") ?: AdminResult.Ok(roles.toList())

    override suspend fun add(draft: com.satisebika.hardware.core.model.StaffDraft): AdminResult<com.satisebika.hardware.core.model.AddStaffOutcome> {
        fail("add")?.let { return it }
        val email = com.satisebika.hardware.core.domain.AdminSignInRules.cleanEmail(draft.email)
        if (members.any { it.email == email }) return AdminResult.Ok(com.satisebika.hardware.core.model.AddStaffOutcome.ALREADY_STAFF)
        return if (email in confirmedLogins) {
            members += com.satisebika.hardware.core.model.StaffMember("u-$email", email, draft.displayName.trim(), draft.roleId, true)
            AdminResult.Ok(com.satisebika.hardware.core.model.AddStaffOutcome.ADDED)
        } else {
            invites.removeAll { it.email == email }
            val code = if (com.satisebika.hardware.core.domain.AdminSignInRules.isMobileOrUsername(draft.email)) "123456" else null
            invites += com.satisebika.hardware.core.model.StaffInvite(email, draft.displayName.trim(), draft.roleId, Instant.EPOCH, code)
            AdminResult.Ok(com.satisebika.hardware.core.model.AddStaffOutcome.INVITED)
        }
    }

    override suspend fun update(edit: com.satisebika.hardware.core.model.StaffEdit): AdminResult<com.satisebika.hardware.core.model.StaffMember> {
        fail("update")?.let { return it }
        val index = members.indexOfFirst { it.userId == edit.userId }
        if (index < 0) return AdminResult.Failed(AdminError.NOT_ALLOWED)
        val next = members[index].copy(displayName = edit.displayName.trim(), roleId = edit.roleId, active = edit.active)
        members[index] = next
        return AdminResult.Ok(next)
    }

    override suspend fun remove(userId: String): AdminResult<Unit> {
        fail("remove")?.let { return it }
        return if (members.removeAll { it.userId == userId }) AdminResult.Ok(Unit) else AdminResult.Failed(AdminError.NOT_ALLOWED)
    }

    override suspend fun cancelInvite(email: String): AdminResult<Unit> {
        fail("cancelInvite")?.let { return it }
        return if (invites.removeAll { it.email == email }) AdminResult.Ok(Unit) else AdminResult.Failed(AdminError.NOT_ALLOWED)
    }

    override suspend fun saveRole(draft: com.satisebika.hardware.core.model.RoleDraft): AdminResult<com.satisebika.hardware.core.model.StaffRole> {
        fail("saveRole")?.let { return it }
        val role = com.satisebika.hardware.core.model.StaffRole(
            id = draft.id ?: "role-${roles.size + 1}",
            name = LocalizedText(draft.nameBn.trim(), draft.nameEn.trim()),
            permissions = draft.permissions,
            isSystem = draft.isSystem,
        )
        val index = roles.indexOfFirst { it.id == role.id }
        if (index >= 0) roles[index] = role else roles += role
        return AdminResult.Ok(role)
    }

    override suspend fun deleteRole(id: String): AdminResult<Unit> {
        fail("deleteRole")?.let { return it }
        if (members.any { it.roleId == id }) return AdminResult.Failed(AdminError.NOT_ALLOWED)
        return if (roles.removeAll { it.id == id && !it.isSystem }) AdminResult.Ok(Unit) else AdminResult.Failed(AdminError.NOT_ALLOWED)
    }
}

/** An activity log for admin tests: [entries] newest first. */
class FakeAdminActivityRepository(
    val entries: List<com.satisebika.hardware.core.model.AuditEntry> = emptyList(),
) : com.satisebika.hardware.core.domain.AdminActivityRepository {
    var failure: AdminError? = null
    val requests = mutableListOf<Long?>()

    override suspend fun page(beforeId: Long?, limit: Int): AdminResult<List<com.satisebika.hardware.core.model.AuditEntry>> {
        requests += beforeId
        failure?.let { return AdminResult.Failed(it) }
        return AdminResult.Ok(entries.filter { beforeId == null || it.id < beforeId }.take(limit))
    }
}

class FakeBrowsingHistoryRepository : com.satisebika.hardware.core.domain.BrowsingHistoryRepository {
    val searches = MutableStateFlow<List<String>>(emptyList())
    val viewed = MutableStateFlow<List<String>>(emptyList())
    override val recentSearches = searches
    override val recentlyViewed = viewed
    override suspend fun addSearch(text: String) {
        searches.value = com.satisebika.hardware.core.domain.Discovery.pushRecent(searches.value, text, 6)
    }
    override suspend fun addViewed(productId: String) {
        viewed.value = com.satisebika.hardware.core.domain.Discovery.pushRecent(viewed.value, productId, 10)
    }
    override suspend fun clearSearches() {
        searches.value = emptyList()
    }
}
