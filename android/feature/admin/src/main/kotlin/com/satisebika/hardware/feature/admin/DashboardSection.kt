package com.satisebika.hardware.feature.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.designsystem.ArtKind
import com.satisebika.hardware.core.designsystem.ArtTile
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.BrandLogo
import com.satisebika.hardware.core.designsystem.component.EmptyState
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.featureapi.AdminFeature
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.DashboardStats
import com.satisebika.hardware.core.model.DayCount
import com.satisebika.hardware.core.model.LowStockItem
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.StatusPill
import java.time.DayOfWeek

/** The admin app's first tab: today's numbers, the week, quick actions and low stock. */
@Composable
internal fun DashboardContent(
    account: AdminAccount,
    tools: List<AdminFeature>,
    dashboard: DashboardUi,
    onOpenRoute: (String) -> Unit,
    onRetry: () -> Unit,
    onToggleLanguage: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val stats = (dashboard as? DashboardUi.Loaded)?.stats
    val routes = tools.map { it.route }.toSet()
    fun opener(route: String): (() -> Unit)? = if (route in routes) ({ onOpenRoute(route) }) else null
    val openInbox = opener(Routes.ADMIN_ENQUIRIES)
    val openProducts = opener(Routes.ADMIN_PRODUCTS)
    val openStock = opener(Routes.ADMIN_STOCK) ?: openProducts

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        DashboardHero(account, stats, showsNumbers = dashboard !is DashboardUi.Hidden, onToggleLanguage)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (dashboard) {
                    DashboardUi.Hidden -> Spacer(Modifier.height(4.dp))
                    DashboardUi.Loading -> Box(Modifier.offset(y = (-40).dp)) {
                        BrandCard(Modifier.fillMaxWidth()) { AdminLoading() }
                    }
                    is DashboardUi.Failed -> Box(Modifier.offset(y = (-40).dp)) {
                        AdminErrorCard(dashboard.error, onRetry = onRetry)
                    }
                    is DashboardUi.Loaded -> StatsCard(dashboard.stats, openInbox, openProducts, openStock)
                }
                if (stats != null) {
                    Column(Modifier.offset(y = (-40).dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (stats.enquiriesWaiting > 0) {
                            WaitingAlert(Formatting.digits(stats.enquiriesWaiting.toString(), language), openInbox)
                        }
                        if (stats.week.isNotEmpty()) WeekChart(stats.week)
                        QuickActions(tools, onOpenRoute)
                        LowStockCard(stats.lowStock, openStock)
                        TopEnquired(stats)
                    }
                } else {
                    QuickActions(tools, onOpenRoute)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DashboardHero(account: AdminAccount, stats: DashboardStats?, showsNumbers: Boolean, onToggleLanguage: () -> Unit) {
    val language = LocalAppLanguage.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brand.Navy)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = if (showsNumbers) 60.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BrandLogo(size = 40.dp, background = Brand.Gold, roof = Brand.Navy, letter = Brand.Navy)
            Column(Modifier.weight(1f)) {
                Text(
                    AdminStrings.appName.resolve(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${account.label} · ${account.roleName.resolve()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AdminColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LanguageButton(onToggleLanguage)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                (if (stats != null) AdminStrings.greeting else AdminStrings.greetingPlain).resolve(),
                style = MaterialTheme.typography.bodyMedium,
                color = AdminColors.Muted,
            )
            if (stats != null) {
                Text(
                    AdminStrings.newHeadline(Formatting.digits(stats.enquiriesNew.toString(), language), stats.enquiriesNew == 0).resolve(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
    }
}

@Composable
private fun StatsCard(stats: DashboardStats, openInbox: (() -> Unit)?, openProducts: (() -> Unit)?, openStock: (() -> Unit)?) {
    Box(Modifier.offset(y = (-40).dp)) {
        BrandCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Stat(AdminStrings.statNew.resolve(), stats.enquiriesNew, AdminColors.OrangeText, Modifier.weight(1f), openInbox)
                Stat(AdminStrings.statWaiting.resolve(), stats.enquiriesWaiting, Brand.Navy, Modifier.weight(1f), openInbox)
                Stat(AdminStrings.statProducts.resolve(), stats.productsActive, Brand.Navy, Modifier.weight(1f), openProducts)
                Stat(
                    AdminStrings.statLow.resolve(),
                    stats.productsLow + stats.productsOut,
                    AdminColors.Red,
                    Modifier.weight(1f),
                    openStock,
                )
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, color: Color, modifier: Modifier, onClick: (() -> Unit)?) {
    val number = Formatting.digits(value.toString(), LocalAppLanguage.current)
    Column(
        modifier
            .heightIn(min = 72.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .clearAndSetSemantics { contentDescription = "$label: $number" }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(number, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WaitingAlert(count: String, onOpen: (() -> Unit)?) {
    Surface(
        onClick = { onOpen?.invoke() },
        enabled = onOpen != null,
        shape = RoundedCornerShape(14.dp),
        color = AdminColors.GoldTint,
        contentColor = AdminColors.GoldText,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp).heightIn(min = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(
                AdminStrings.waitingAlert(count).resolve(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (onOpen != null) {
                Text(AdminStrings.see.resolve(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WeekChart(week: List<DayCount>) {
    val language = LocalAppLanguage.current
    val total = week.sumOf { it.count }
    val most = week.maxOf { it.count }.coerceAtLeast(1)
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    AdminStrings.weekTitle.resolve(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Text(
                    AdminStrings.weekTotal(Formatting.digits(total.toString(), language)).resolve(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = AdminColors.Green,
                )
            }
            Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                week.forEachIndexed { index, day ->
                    val today = index == week.lastIndex
                    val number = Formatting.digits(day.count.toString(), language)
                    val name = dayName(day.date.dayOfWeek, language)
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clearAndSetSemantics { contentDescription = "$name: $number" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(number, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val fraction = day.count.toFloat() / most
                        Box(
                            Modifier
                                .padding(top = 2.dp)
                                .fillMaxWidth()
                                .height((6 + 70 * fraction).dp)
                                .background(if (today) Brand.Orange else Brand.Navy, RoundedCornerShape(6.dp)),
                        )
                        Text(
                            name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
                            color = if (today) Brand.Orange else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun dayName(day: DayOfWeek, language: AppLanguage): String = when (language) {
    AppLanguage.BN -> when (day) {
        DayOfWeek.SUNDAY -> "রবি"
        DayOfWeek.MONDAY -> "সোম"
        DayOfWeek.TUESDAY -> "মঙ্গল"
        DayOfWeek.WEDNESDAY -> "বুধ"
        DayOfWeek.THURSDAY -> "বৃহঃ"
        DayOfWeek.FRIDAY -> "শুক্র"
        DayOfWeek.SATURDAY -> "শনি"
    }
    AppLanguage.EN -> when (day) {
        DayOfWeek.SUNDAY -> "Sun"
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
    }
}

/** Tools as tiles, three to a row; [skipTabs] leaves out the two that have their own tab. */
@Composable
internal fun QuickActions(
    tools: List<AdminFeature>,
    onOpenRoute: (String) -> Unit,
    title: String = AdminStrings.quickActions.resolve(),
    skipTabs: Boolean = true,
) {
    val shown = if (skipTabs) tools.filter { it.route != Routes.ADMIN_ENQUIRIES && it.route != Routes.ADMIN_PRODUCTS } else tools
    if (shown.isEmpty()) {
        if (tools.isEmpty()) {
            BrandCard(Modifier.fillMaxWidth()) {
                EmptyState(AdminStrings.noToolsTitle.resolve(), AdminStrings.noToolsBody.resolve())
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        shown.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tool -> ToolTile(tool, Modifier.weight(1f)) { onOpenRoute(tool.route) } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ToolTile(tool: AdminFeature, modifier: Modifier, onClick: () -> Unit) {
    val (tint, container) = toolColors(tool.route)
    BrandCard(modifier, onClick = onClick) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconBadge(tool.icon, tint = tint, container = container, size = 44.dp, iconSize = 22.dp)
            Text(
                tool.title.resolve(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun toolColors(route: String): Pair<Color, Color> = when (route) {
    Routes.ADMIN_ENQUIRIES -> AdminColors.OrangeText to AdminColors.OrangeSoft
    Routes.ADMIN_PRODUCTS -> Brand.Navy to Brand.NavyTint
    Routes.ADMIN_STOCK -> AdminColors.OrangeText to AdminColors.OrangeSoft
    Routes.ADMIN_CATEGORIES -> AdminColors.Blue to AdminColors.BlueTint
    Routes.ADMIN_BANNERS -> AdminColors.Purple to AdminColors.PurpleTint
    Routes.ADMIN_NOTICES -> AdminColors.GoldText to AdminColors.GoldTint
    Routes.ADMIN_SETTINGS -> AdminColors.Green to AdminColors.GreenTint
    Routes.ADMIN_STAFF -> AdminColors.Blue to AdminColors.BlueTint
    Routes.ADMIN_ROLES -> AdminColors.Purple to AdminColors.PurpleTint
    Routes.ADMIN_ACTIVITY -> AdminColors.GoldText to AdminColors.GoldTint
    else -> Brand.Navy to Brand.NavyTint
}

@Composable
private fun LowStockCard(items: List<LowStockItem>, onOpenStock: (() -> Unit)?) {
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    AdminStrings.lowStockTitle.resolve(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (onOpenStock != null && items.isNotEmpty()) {
                    TextButton(onClick = onOpenStock, modifier = Modifier.heightIn(min = 40.dp)) {
                        Text(AdminStrings.updateStock.resolve(), color = Brand.Orange, fontWeight = FontWeight.Bold)
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = Brand.Orange)
                    }
                }
            }
            if (items.isEmpty()) {
                Text(AdminStrings.allGood.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ArtTile(ArtKind.forProduct(item.id, item.categoryId), Modifier.size(40.dp), artSize = 30.dp, corner = 10.dp)
                    Text(
                        item.name.resolve(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.outOfStock) {
                        StatusPill(AdminStrings.outOfStockPill.resolve(), AdminColors.Red, AdminColors.RedTint)
                    } else {
                        StatusPill(AdminStrings.lowPill.resolve(), AdminColors.OrangeText, AdminColors.OrangeSoft)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopEnquired(stats: DashboardStats) {
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                AdminStrings.topEnquired.resolve(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            if (stats.topEnquired.isEmpty()) {
                Text(AdminStrings.noEnquiriesYet.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            stats.topEnquired.forEachIndexed { index, (name, count) ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        AdminStrings.timesAsked(Formatting.digits(count.toString(), language)).resolve(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Brand.Orange,
                    )
                }
            }
        }
    }
}
