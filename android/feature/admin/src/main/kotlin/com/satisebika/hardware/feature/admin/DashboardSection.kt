package com.satisebika.hardware.feature.admin

import androidx.compose.ui.graphics.drawscope.clipRect
import com.satisebika.hardware.core.designsystem.animatedNumber
import com.satisebika.hardware.core.designsystem.drawInProgress
import kotlin.math.roundToLong
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.satisebika.hardware.core.designsystem.SatisebikaHeader
import com.satisebika.hardware.core.model.Permissions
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

/** The admin app's first tab: today's sales and numbers, the week, quick actions and low stock. */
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
    val openReports = opener(Routes.ADMIN_REPORTS)
    val canBill = Routes.ADMIN_SALES in routes && account.can(Permissions.SALES_CREATE)

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState()),
        ) {
            DashboardHero(account, stats, onToggleLanguage)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = if (canBill) 96.dp else 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (account.can(Permissions.REPORTS_VIEW) && Routes.ADMIN_SALES in routes) {
                        TodaySalesCard(refreshKey = dashboard, onOpenReports = openReports)
                        InsightsCarousel()
                    }
                    when (dashboard) {
                        DashboardUi.Hidden -> Unit
                        DashboardUi.Loading -> BrandCard(Modifier.fillMaxWidth()) { AdminLoading() }
                        is DashboardUi.Failed -> AdminErrorCard(dashboard.error, onRetry = onRetry)
                        is DashboardUi.Loaded -> StatsGrid(dashboard.stats, openInbox, openProducts, openStock)
                    }
                    if (stats != null) {
                        if (stats.enquiriesWaiting > 0) {
                            WaitingAlert(Formatting.digits(stats.enquiriesWaiting.toString(), language), openInbox)
                        }
                        if (stats.week.isNotEmpty()) WeekChart(stats.week)
                        QuickActions(tools, onOpenRoute)
                        LowStockCard(stats.lowStock, openStock)
                        TopEnquired(stats)
                    } else {
                        QuickActions(tools, onOpenRoute)
                    }
                }
            }
        }
        if (canBill) {
            // The yellow button is the one main action on the screen: start a bill from anywhere on the dashboard.
            ExtendedFloatingActionButton(
                onClick = { onOpenRoute("${Routes.ADMIN_SALES}/new") },
                containerColor = Brand.Yellow,
                contentColor = Brand.Ink,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(AdminStrings.newBill.resolve(), fontWeight = FontWeight.ExtraBold) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }
}

@Composable
private fun DashboardHero(account: AdminAccount, stats: DashboardStats?, onToggleLanguage: () -> Unit) {
    val language = LocalAppLanguage.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(SatisebikaHeader.color, RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
            .statusBarsPadding()
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BrandLogo(size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    AdminStrings.appName.resolve(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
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
                    color = Color.White,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
    }
}

/** Four number cards, two by two, each opening the screen it counts. */
@Composable
private fun StatsGrid(stats: DashboardStats, openInbox: (() -> Unit)?, openProducts: (() -> Unit)?, openStock: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(AdminStrings.statNew.resolve(), stats.enquiriesNew, Brand.Blue, AdminStrings.answer.resolve(), Modifier.weight(1f), openInbox)
            Stat(AdminStrings.statWaiting.resolve(), stats.enquiriesWaiting, AdminColors.OrangeText, AdminStrings.see.resolve(), Modifier.weight(1f), openInbox)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(AdminStrings.statProducts.resolve(), stats.productsActive, Brand.Ink, AdminStrings.see.resolve(), Modifier.weight(1f), openProducts)
            Stat(
                AdminStrings.statLow.resolve(),
                stats.productsLow + stats.productsOut,
                Brand.Closed,
                AdminStrings.see.resolve(),
                Modifier.weight(1f),
                openStock,
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, color: Color, link: String, modifier: Modifier, onClick: (() -> Unit)?) {
    val number = Formatting.digits(value.toString(), LocalAppLanguage.current)
    // The figure counts up when the dashboard opens; screen readers get the final number.
    val shown = Formatting.digits(animatedNumber(value.toDouble()).roundToLong().toString(), LocalAppLanguage.current)
    BrandCard(modifier, onClick = onClick) {
        Column(
            Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = "$label: $number" }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(shown, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = color)
            if (onClick != null) {
                Text("$link ›", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
            }
        }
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

/** Enquiries on each of the last seven days as a line, today marked with a dot. */
@Composable
private fun WeekChart(week: List<DayCount>) {
    val language = LocalAppLanguage.current
    val total = week.sumOf { it.count }
    val most = week.maxOf { it.count }.coerceAtLeast(1)
    val line = Brand.Blue
    val fill = Brand.Blue.copy(alpha = 0.10f)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val description = week.joinToString(", ") {
        "${dayName(it.date.dayOfWeek, language)}: ${Formatting.digits(it.count.toString(), language)}"
    }
    // The line draws itself from left to right when the dashboard opens.
    val progress = drawInProgress(week)
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    AdminStrings.weekTitle.resolve(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Text(
                    AdminStrings.weekTotal(Formatting.digits(total.toString(), language)).resolve(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Brand.Blue,
                )
            }
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clearAndSetSemantics { contentDescription = description },
            ) {
                val w = size.width
                val h = size.height
                val top = 8.dp.toPx()
                val bottom = h - 6.dp.toPx()
                for (i in 0..2) {
                    val y = top + (bottom - top) * i / 2f
                    drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }
                val step = if (week.size > 1) w / (week.size - 1) else 0f
                val points = week.mapIndexed { index, day ->
                    Offset(index * step, bottom - (bottom - top) * day.count / most.toFloat())
                }
                val path = Path().apply {
                    points.forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
                }
                val area = Path().apply {
                    addPath(path)
                    lineTo(points.last().x, bottom)
                    lineTo(points.first().x, bottom)
                    close()
                }
                clipRect(right = w * progress + 6.dp.toPx()) {
                    drawPath(area, fill)
                    drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                if (progress >= 1f) {
                    drawCircle(Color.White, radius = 6.dp.toPx(), center = points.last())
                    drawCircle(line, radius = 4.dp.toPx(), center = points.last())
                }
            }
            Row(Modifier.fillMaxWidth()) {
                week.forEachIndexed { index, day ->
                    val today = index == week.lastIndex
                    Text(
                        dayName(day.date.dayOfWeek, language),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
                        color = if (today) Brand.Blue else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = when (index) {
                            0 -> TextAlign.Start
                            week.lastIndex -> TextAlign.End
                            else -> TextAlign.Center
                        },
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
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
    Routes.ADMIN_PRODUCTS -> Brand.Blue to Brand.BlueTint
    Routes.ADMIN_STOCK -> AdminColors.OrangeText to AdminColors.OrangeSoft
    Routes.ADMIN_CATEGORIES -> AdminColors.Blue to AdminColors.BlueTint
    Routes.ADMIN_BANNERS -> AdminColors.Purple to AdminColors.PurpleTint
    Routes.ADMIN_NOTICES -> AdminColors.GoldText to AdminColors.GoldTint
    Routes.ADMIN_SETTINGS -> AdminColors.Green to AdminColors.GreenTint
    Routes.ADMIN_STAFF -> AdminColors.Blue to AdminColors.BlueTint
    Routes.ADMIN_ROLES -> AdminColors.Purple to AdminColors.PurpleTint
    Routes.ADMIN_ACTIVITY -> AdminColors.GoldText to AdminColors.GoldTint
    else -> Brand.Blue to Brand.BlueTint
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
                        Text(AdminStrings.updateStock.resolve(), color = Brand.Blue, fontWeight = FontWeight.Bold)
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = Brand.Blue)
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
                        color = Brand.Blue,
                    )
                }
            }
        }
    }
}
