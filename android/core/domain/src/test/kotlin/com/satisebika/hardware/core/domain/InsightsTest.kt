package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.SalesReport
import com.satisebika.hardware.core.model.SlowProduct
import com.satisebika.hardware.core.model.TopProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsTest {
    private fun report(sales: Double, top: List<TopProduct> = emptyList(), slow: List<SlowProduct> = emptyList()) = SalesReport(
        sales = sales, bills = 1, discount = 0.0, cost = 0.0, grossProfit = 0.0, expenses = 0.0, netProfit = 0.0,
        cash = sales, upi = 0.0, due = 0.0, uncostedLines = 0, byDay = emptyList(), top = top, slow = slow,
        stockValue = 0.0, expensesByCategory = emptyList(),
    )

    private val cement = LocalizedText("সিমেন্ট", "Cement")

    @Test fun allThreeCards() {
        val today = report(
            1200.0,
            top = listOf(TopProduct("c", cement, LocalizedText("ব্যাগ", "bag"), 3.0, 1140.0, 90.0)),
            slow = listOf(
                SlowProduct("t", LocalizedText("ট্যাঙ্ক", "Tank"), LocalizedText.Empty, 2.0, 5000.0, null),
                SlowProduct("p", LocalizedText("পাইপ", "Pipe"), LocalizedText.Empty, 10.0, 800.0, null),
            ),
        )
        val cards = Insights.build(today, report(1000.0))
        assertEquals(Insight.BestSeller(cement, LocalizedText("ব্যাগ", "bag"), 3.0, 1140.0), cards[0])
        assertEquals(Insight.VsLastWeek(1200.0, 1000.0, 20), cards[1])
        assertEquals(Insight.SlowItems(listOf(LocalizedText("ট্যাঙ্ক", "Tank"), LocalizedText("পাইপ", "Pipe")), 2, 5800.0), cards[2])
    }

    @Test fun noSalesLastWeekHasNoPercent() =
        assertEquals(listOf(Insight.VsLastWeek(500.0, 0.0, null)), Insights.build(report(500.0), report(0.0)))

    @Test fun quietDaysShowNothing() =
        assertTrue(Insights.build(report(0.0), report(0.0)).isEmpty())
}
