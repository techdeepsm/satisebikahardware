package com.satisebika.hardware.core.featureapi

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraphBuilder
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.LocalizedText
import kotlinx.coroutines.flow.Flow

/*
 * How features plug in. Each :feature:* module contributes implementations of these
 * interfaces with Hilt @IntoSet bindings. The app shell reads the sets through
 * FeatureRegistry and never names a feature directly, so adding a feature module
 * never means editing another one. See docs/ARCHITECTURE.md.
 */

/** Navigation the shell offers to features, so features never depend on each other. */
interface AppNavigator {
    fun navigate(route: String)
    fun openProduct(productId: String)
    fun openCategory(categoryId: String)

    /** Switches to a bottom-bar tab as a tap on the tab would, keeping each tab's place. */
    fun openTab(route: String) = navigate(route)
    fun back()
}

/**
 * A slot in the customer bottom bar. Lower [order] sits further left. [badge] is a live count
 * shown on the tab (the enquiry list's size); 0 hides it.
 */
data class BottomBarEntry(
    val label: LocalizedText,
    val icon: ImageVector,
    val order: Int,
    val badge: Flow<Int>? = null,
)

/** A customer-facing feature: its screens and, optionally, a bottom-bar tab. */
interface CustomerFeature {
    /** Feature flag that switches the whole feature; shown only when active. */
    val flagKey: String

    /** Start route of the feature (the bottom-bar tab opens this). */
    val route: String

    val bottomBar: BottomBarEntry? get() = null

    /** True for a feature reached from the top bar (Settings) rather than the bottom bar. */
    val topBarAction: TopBarAction? get() = null

    fun NavGraphBuilder.register(navigator: AppNavigator)
}

data class TopBarAction(val label: LocalizedText, val icon: ImageVector)

/** Draws one Home section type. Unknown section types are skipped, never shown blank. */
interface HomeSectionRenderer {
    /** Matches [HomeSection.type]. */
    val type: String

    /** Feature flag that must be active for this section to appear. */
    val flagKey: String

    @Composable
    fun Content(section: HomeSection, navigator: AppNavigator)
}

/** An admin module: a dashboard tile and its screens, gated by a permission. */
interface AdminFeature {
    val flagKey: String
    val route: String
    val requiredPermission: String
    val title: LocalizedText
    val icon: ImageVector
    val order: Int

    fun NavGraphBuilder.register(navigator: AppNavigator)
}

/**
 * Wraps every admin screen. It shows [content] only to a signed-in admin whose role has
 * [permission]; anyone else sees the sign-in screen or a "no permission" message instead.
 * Inject it into an [AdminFeature] and use it in each composable the feature registers.
 * The server checks the same permission on every change, so this is about what is shown.
 */
interface AdminGuard {
    @Composable
    fun RequirePermission(permission: String, navigator: AppNavigator, content: @Composable () -> Unit)
}
