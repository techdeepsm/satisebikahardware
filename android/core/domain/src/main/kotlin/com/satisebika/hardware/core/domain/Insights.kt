package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.SalesReport
import kotlin.math.roundToInt

/** One swipeable card on the admin dashboard. */
sealed interface Insight {
    /** Today's best seller by takings. */
    data class BestSeller(val name: LocalizedText, val unit: LocalizedText, val qty: Double, val sales: Double) : Insight

    /** Today against the same weekday last week; [changePercent] is null when last week had no sales. */
    data class VsLastWeek(val today: Double, val lastWeek: Double, val changePercent: Int?) : Insight

    /** Stock that hasn't sold in 60 days, biggest value first. */
    data class SlowItems(val names: List<LocalizedText>, val count: Int, val value: Double) : Insight
}

object Insights {
    fun build(today: SalesReport, sameDayLastWeek: SalesReport?): List<Insight> = buildList {
        today.top.firstOrNull()?.let { add(Insight.BestSeller(it.name, it.unit, it.qty, it.sales)) }
        if (sameDayLastWeek != null && (today.sales > 0 || sameDayLastWeek.sales > 0)) {
            val change = if (sameDayLastWeek.sales > 0) {
                ((today.sales - sameDayLastWeek.sales) / sameDayLastWeek.sales * 100).roundToInt()
            } else {
                null
            }
            add(Insight.VsLastWeek(today.sales, sameDayLastWeek.sales, change))
        }
        if (today.slow.isNotEmpty()) {
            add(Insight.SlowItems(today.slow.take(3).map { it.name }, today.slow.size, today.slow.sumOf { it.value }))
        }
    }
}
