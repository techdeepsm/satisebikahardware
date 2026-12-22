package com.satisebika.hardware.feature.admin

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.ui.text.style.TextOverflow
import com.satisebika.hardware.core.designsystem.animatedNumber
import com.satisebika.hardware.core.domain.Insight
import com.satisebika.hardware.core.domain.Insights
import com.satisebika.hardware.core.domain.InventoryRules
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.SalesReport
import com.satisebika.hardware.core.ui.formatPrice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Today's sales for the dashboard. Only owners who may see reports ask for it. */
@HiltViewModel
class DashboardSalesViewModel @Inject constructor(
    private val sales: AdminSalesRepository,
) : ViewModel() {
    private val mutableToday = MutableStateFlow<SalesReport?>(null)
    val today: StateFlow<SalesReport?> = mutableToday.asStateFlow()

    private val mutableInsights = MutableStateFlow<List<Insight>>(emptyList())
    val insights: StateFlow<List<Insight>> = mutableInsights.asStateFlow()

    fun load() {
        viewModelScope.launch {
            val date = LocalDate.now(ContentRules.STORE_ZONE)
            // A failure just leaves the card out; the Reports screen shows the error in full.
            val report = (sales.report(date, date) as? AdminResult.Ok)?.value
            mutableToday.value = report
            if (report != null) {
                val weekAgo = date.minusWeeks(1)
                val lastWeek = (sales.report(weekAgo, weekAgo) as? AdminResult.Ok)?.value
                mutableInsights.value = Insights.build(report, lastWeek)
            }
        }
    }
}

/** A big white card with today's takings, bills and profit, and a link to Reports. */
@Composable
internal fun TodaySalesCard(refreshKey: Any?, onOpenReports: (() -> Unit)?, viewModel: DashboardSalesViewModel = hiltViewModel()) {
    LaunchedEffect(refreshKey) { viewModel.load() }
    val report by viewModel.today.collectAsStateWithLifecycle()
    val today = report ?: return
    val language = LocalAppLanguage.current
    BrandCard(Modifier.fillMaxWidth(), onClick = onOpenReports) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    AdminStrings.todaySales.resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (onOpenReports != null) {
                    Text(AdminStrings.openReports.resolve(), style = MaterialTheme.typography.labelLarge, color = Brand.Blue)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = Brand.Blue, modifier = Modifier.size(20.dp))
                }
            }
            // The takings roll up from zero when the dashboard opens.
            Text(
                formatPrice(roundMoney(animatedNumber(today.sales)), language),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    AdminStrings.billsToday(Formatting.digits(today.bills.toString(), language)).resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    AdminStrings.profitToday(formatPrice(today.grossProfit, language)).resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (today.grossProfit >= 0) Brand.OpenText else Brand.Closed,
                )
            }
        }
    }
}

private fun roundMoney(value: Double): Double = kotlin.math.round(value)

/** Swipeable cards under today's sales: best seller, against last week, stock not selling. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun InsightsCarousel(viewModel: DashboardSalesViewModel = hiltViewModel()) {
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    if (insights.isEmpty()) return
    val pager = rememberPagerState { insights.size }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pager,
            pageSpacing = 10.dp,
            contentPadding = PaddingValues(end = if (insights.size > 1) 36.dp else 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            InsightCard(insights[page])
        }
        if (insights.size > 1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(insights.size) { index ->
                    val selected = index == pager.currentPage
                    val width by animateDpAsState(if (selected) 18.dp else 6.dp, label = "dot")
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(width = width, height = 6.dp)
                            .background(if (selected) Brand.Blue else MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightCard(insight: Insight) {
    val language = LocalAppLanguage.current
    val (icon, tint, tintBg) = when (insight) {
        is Insight.BestSeller -> Triple(Icons.Outlined.EmojiEvents, Brand.Amber, Brand.YellowTint)
        is Insight.VsLastWeek -> if ((insight.changePercent ?: 1) >= 0) {
            Triple(Icons.AutoMirrored.Outlined.TrendingUp, Brand.Open, Brand.OpenTint)
        } else {
            Triple(Icons.AutoMirrored.Outlined.TrendingDown, Brand.Closed, Brand.ClosedTint)
        }
        is Insight.SlowItems -> Triple(Icons.Outlined.HourglassEmpty, Brand.Blue, Brand.BlueTint)
    }
    val (title, big, small) = when (insight) {
        is Insight.BestSeller -> Triple(
            AdminStrings.insightBest.resolve(),
            insight.name.resolve(),
            AdminStrings.insightBestLine(
                Formatting.digits(InventoryRules.plain(insight.qty), language),
                insight.unit.resolve(),
                formatPrice(insight.sales, language),
            ).resolve(),
        )
        is Insight.VsLastWeek -> Triple(
            AdminStrings.insightWeek.resolve(),
            when (val change = insight.changePercent) {
                null -> formatPrice(insight.today, language)
                0 -> AdminStrings.insightSame.resolve()
                else -> {
                    val digits = Formatting.digits(kotlin.math.abs(change).toString(), language)
                    (if (change > 0) AdminStrings.insightUp(digits) else AdminStrings.insightDown(digits)).resolve()
                }
            },
            if (insight.lastWeek > 0) {
                AdminStrings.insightLastWeek(formatPrice(insight.lastWeek, language)).resolve()
            } else {
                AdminStrings.insightNoLastWeek.resolve()
            },
        )
        is Insight.SlowItems -> Triple(
            AdminStrings.insightSlow.resolve(),
            insight.names.joinToString(", ") { it.get(language) },
            AdminStrings.insightSlowLine(
                Formatting.digits(insight.count.toString(), language),
                formatPrice(insight.value, language),
            ).resolve(),
        )
    }
    BrandCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(tintBg, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(big, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(small, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
