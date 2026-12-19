package com.satisebika.hardware.feature.admin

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

    fun load() {
        viewModelScope.launch {
            val date = LocalDate.now(ContentRules.STORE_ZONE)
            // A failure just leaves the card out; the Reports screen shows the error in full.
            mutableToday.value = (sales.report(date, date) as? AdminResult.Ok)?.value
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
            Text(
                formatPrice(today.sales, language),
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
