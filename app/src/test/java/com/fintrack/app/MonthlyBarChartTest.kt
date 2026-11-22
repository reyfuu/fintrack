package com.fintrack.app

import com.fintrack.app.ui.dashboard.shouldShowMonthLabel
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthlyBarChartTest {

    @Test
    fun shouldShowMonthLabel_neverPlacesAdjacentLabelsFor8To12Months() {
        for (count in listOf(7, 8, 9, 10, 11, 12)) {
            val shown = (0 until count).filter { shouldShowMonthLabel(it, count) }
            assertTrue("Expected last index shown for count=$count", shown.contains(count - 1))
            for (i in 1 until shown.size) {
                val gap = shown[i] - shown[i - 1]
                assertTrue(
                    "Adjacent labels at ${shown[i - 1]} and ${shown[i]} for count=$count",
                    gap >= 2
                )
            }
        }
    }
}
