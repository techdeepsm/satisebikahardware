package com.satisebika.hardware.feature.admincash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.SavedTick
import com.satisebika.hardware.core.designsystem.animatedNumber
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.domain.AdminAuthRepository
import com.satisebika.hardware.core.domain.AdminCashRepository
import com.satisebika.hardware.core.domain.AdminDashboardRepository
import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.domain.StoreSettingsRepository
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.CashDay
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.SalesReport
import com.satisebika.hardware.core.ui.AdminColors
import com.satisebika.hardware.core.ui.AdminErrorCard
import com.satisebika.hardware.core.ui.AdminHeader
import com.satisebika.hardware.core.ui.AdminLoading
import com.satisebika.hardware.core.ui.AdminWidth
import com.satisebika.hardware.core.ui.ShareImages
import com.satisebika.hardware.core.ui.ShareImages.FontWeightName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlin.math.abs

internal const val ARG_SUMMARY_DATE = "date"

data class DaySummaryUiState(
    val date: LocalDate,
    val loading: Boolean = true,
    val error: AdminError? = null,
    val day: CashDay? = null,
    /** Null when this login may not see profit and reports. */
    val report: SalesReport? = null,
    /** Null when the date is older than the dashboard's last seven days. */
    val enquiries: Int? = null,
)

/** One screen for the end of the day: takings, profit, expenses, enquiries and the cash box, ready to share. */
@HiltViewModel
class DaySummaryViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val cash: AdminCashRepository,
    private val sales: AdminSalesRepository,
    private val dashboard: AdminDashboardRepository,
    private val settings: StoreSettingsRepository,
    auth: AdminAuthRepository,
) : ViewModel() {
    private val date: LocalDate = savedState.get<String>(ARG_SUMMARY_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?: LocalDate.now(SHOP_ZONE)
    private val canSeeReports = (auth.session.value as? AdminSession.SignedIn)?.account?.can(Permissions.REPORTS_VIEW) == true

    private val mutableState = MutableStateFlow(DaySummaryUiState(date))
    val state: StateFlow<DaySummaryUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun load() {
        mutableState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val report = async { if (canSeeReports) (sales.report(date, date) as? AdminResult.Ok)?.value else null }
            val enquiries = async {
                (dashboard.load() as? AdminResult.Ok)?.value?.week?.firstOrNull { it.date == date }?.count
            }
            when (val day = cash.cashDay(date)) {
                is AdminResult.Ok -> mutableState.update {
                    it.copy(loading = false, day = day.value, report = report.await(), enquiries = enquiries.await())
                }
                is AdminResult.Failed -> mutableState.update { it.copy(loading = false, error = day.error) }
            }
        }
    }

    /** Draws the summary picture and opens sharing. */
    suspend fun share(context: Context, language: AppLanguage): Boolean {
        val current = mutableState.value
        val day = current.day ?: return false
        val store = settings.observeSettings().first()
        val bitmap = withContext(Dispatchers.Default) {
            SummaryPicture.draw(context, store.name.get(language), current.copy(day = day), language)
        }
        ShareImages.share(
            context,
            bitmap,
            "day-${current.date}",
            "${CashStrings.summaryTitle.get(language)} · ${dateText(current.date, language)}",
            CashStrings.summaryShare.get(language),
        )
        return true
    }
}

private val DATE = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy")

private fun dateText(date: LocalDate, language: AppLanguage) = Formatting.digits(DATE.format(date), language)

/** The figures as label and value pairs, in the order both the screen and the picture show them. */
private fun figures(state: DaySummaryUiState, language: AppLanguage): List<Triple<String, String, Color?>> {
    val day = state.day ?: return emptyList()
    val report = state.report
    return buildList {
        add(Triple(CashStrings.summaryBills.get(language), Formatting.digits(day.bills.toString(), language), null))
        if (report != null) {
            add(Triple(CashStrings.summaryProfit.get(language), moneyText(report.grossProfit, language), Brand.OpenText))
            add(Triple(CashStrings.summaryExpenses.get(language), moneyText(report.expenses, language), null))
            add(Triple(CashStrings.summaryNet.get(language), moneyText(report.netProfit, language), if (report.netProfit >= 0) Brand.OpenText else Brand.Closed))
            add(Triple(CashStrings.summaryCash.get(language), moneyText(report.cash, language), null))
            add(Triple(CashStrings.summaryUpi.get(language), moneyText(report.upi, language), null))
            if (report.due > 0.004) add(Triple(CashStrings.summaryDue.get(language), moneyText(report.due, language), Brand.Closed))
            report.top.firstOrNull()?.let { add(Triple(CashStrings.summaryBest.get(language), it.name.get(language), null)) }
        } else {
            add(Triple(CashStrings.summaryCash.get(language), moneyText(day.cashSales, language), null))
            add(Triple(CashStrings.summaryUpi.get(language), moneyText(day.upiSales, language), null))
            add(Triple(CashStrings.summaryExpenses.get(language), moneyText(day.cashExpenses, language), null))
        }
        state.enquiries?.let { add(Triple(CashStrings.summaryEnquiries.get(language), Formatting.digits(it.toString(), language), null)) }
        day.close?.let { close ->
            val diff = close.difference
            val text = when {
                abs(diff) < 0.005 -> CashStrings.matched.get(language)
                diff > 0 -> CashStrings.extra(moneyText(diff, language)).get(language)
                else -> CashStrings.short(moneyText(-diff, language)).get(language)
            }
            add(Triple(CashStrings.summaryBox.get(language), text, if (abs(diff) < 0.005) Brand.OpenText else Brand.Closed))
        }
    }
}

private fun salesTotal(state: DaySummaryUiState): Double =
    state.report?.sales ?: state.day?.let { it.cashSales + it.upiSales } ?: 0.0

@Composable
internal fun DaySummaryScreen(viewModel: DaySummaryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    val failedText = CashStrings.summaryFailed.resolve()
    AdminWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { AdminHeader(CashStrings.summaryTitle.resolve(), subtitle = dateText(state.date, language)) }
            state.error?.let { error -> item { AdminErrorCard(error, onRetry = viewModel::load) } }
            if (state.loading) item { AdminLoading() }
            val day = state.day
            if (day != null) {
                item {
                    BrandCard(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (day.close != null) SavedTick(size = 56.dp) else {
                                Text(CashStrings.summaryNotClosed.resolve(), color = AdminColors.OrangeText, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(CashStrings.summarySales.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                moneyText(kotlin.math.round(animatedNumber(salesTotal(state))), language),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Brand.Blue,
                            )
                        }
                    }
                }
                item {
                    BrandCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            figures(state, language).forEachIndexed { index, (label, value, color) ->
                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color ?: MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = {
                            if (!sharing) {
                                sharing = true
                                scope.launch {
                                    val ok = try {
                                        viewModel.share(context, language)
                                    } finally {
                                        sharing = false
                                    }
                                    if (!ok) Toast.makeText(context, failedText, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = !sharing,
                        colors = ButtonDefaults.buttonColors(containerColor = Brand.Yellow, contentColor = Brand.Ink),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(CashStrings.summaryShare.resolve(), modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** The summary as a picture for WhatsApp: the shop, the date, the takings and each figure. */
private object SummaryPicture {
    private const val W = 1080
    private const val PAD = 64f

    fun draw(context: Context, shopName: String, state: DaySummaryUiState, language: AppLanguage): Bitmap {
        val rows = figures(state, language)
        val height = (230 + 220 + rows.size * 92 + 80)
        val bitmap = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        val width = W - 2 * PAD.toInt()
        canvas.drawRect(0f, 0f, W.toFloat(), 230f, Paint().apply { color = Brand.Blue.toArgb() })
        ShareImages.drawText(canvas, shopName, ShareImages.paint(context, 52f, android.graphics.Color.WHITE, FontWeightName.EXTRA_BOLD), PAD, 40f, width, 1)
        ShareImages.drawText(
            canvas,
            "${CashStrings.summaryTitle.get(language)} · ${dateText(state.date, language)}",
            ShareImages.paint(context, 34f, Brand.OnBlueMuted.toArgb()),
            PAD,
            124f,
            width,
            2,
        )
        ShareImages.drawText(canvas, CashStrings.summarySales.get(language), ShareImages.paint(context, 34f, Brand.Muted.toArgb()), PAD, 270f, width, 1)
        ShareImages.drawText(
            canvas,
            moneyText(salesTotal(state), language),
            ShareImages.paint(context, 80f, Brand.Blue.toArgb(), FontWeightName.EXTRA_BOLD),
            PAD,
            320f,
            width,
            1,
        )
        var y = 450f
        rows.forEach { (label, value, color) ->
            canvas.drawLine(PAD, y, W - PAD, y, Paint().apply { this.color = Brand.Hairline.toArgb(); strokeWidth = 3f })
            ShareImages.drawText(canvas, label, ShareImages.paint(context, 36f, Brand.Ink.toArgb()), PAD, y + 22f, width / 2, 1)
            ShareImages.drawText(
                canvas,
                value,
                ShareImages.paint(context, 38f, (color ?: Brand.Ink).toArgb(), FontWeightName.BOLD),
                PAD,
                y + 20f,
                width,
                1,
                Layout.Alignment.ALIGN_OPPOSITE,
            )
            y += 92f
        }
        return bitmap
    }
}
