package io.github.eightbrows.appwatch.ui.status

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.eightbrows.appwatch.model.ReviewStatus
import io.github.eightbrows.appwatch.ui.theme.DarkAppWatchColors
import io.github.eightbrows.appwatch.ui.theme.LightAppWatchColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusButtonOrderTest {

    @Test
    fun order_isSafeSideFirst() {
        assertEquals(
            listOf(ReviewStatus.OK, ReviewStatus.CAUTION_HANDLED, ReviewStatus.CAUTION, ReviewStatus.UNCONFIRMED),
            STATUS_BUTTON_ORDER,
        )
        assertEquals(ReviewStatus.entries.toSet(), STATUS_BUTTON_ORDER.toSet())
    }

    @Test
    fun unconfirmedFill_hasEnoughContrast() {
        listOf(LightAppWatchColors, DarkAppWatchColors).forEach { colors ->
            val ratio = contrast(colors.unconfirmedFill, colors.onUnconfirmedFill)
            assertTrue("contrast $ratio", ratio >= 4.5)
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
}
