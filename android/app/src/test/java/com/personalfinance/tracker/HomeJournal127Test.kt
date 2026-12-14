package com.personalfinance.tracker

import com.personalfinance.tracker.ui.common.moneyText
import com.personalfinance.tracker.ui.home.spendingShare
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class HomeJournal127Test {
    @Test fun formatsMinorUnitsExactlyWithoutFloatingPointOrChangingSign() {
        assertEquals("+4,967.70\u00a0BYN", moneyText(496770, Locale.US, "BYN", signed = true))
        assertEquals("−1\u00a0858,90\u00a0BYN", moneyText(-185890, Locale.forLanguageTag("ru"), "BYN", true))
        assertEquals("0.00", moneyText(0, Locale.US, signed = true))
        assertEquals("−92,233,720,368,547,758.08", moneyText(Long.MIN_VALUE, Locale.US))
    }

    @Test fun shareIsAbsentWithoutIncomeAndNeverRoundsAnOverspendDownToNormal() {
        assertNull(spendingShare(0, 100, Locale.US))
        assertNull(spendingShare(0, 0, Locale.US))
        assertEquals("37,4", spendingShare(496770, 185890, Locale.forLanguageTag("ru"))!!.percent)
        assertEquals(0f, spendingShare(100, 0, Locale.US)!!.fraction)
        assertFalse(spendingShare(100, 100, Locale.US)!!.over)
        val over = spendingShare(100, 130, Locale.US)!!
        assertEquals("130", over.percent)
        assertEquals(1f, over.fraction)
        assertTrue(over.over)
        assertTrue(spendingShare(Long.MAX_VALUE - 1, Long.MAX_VALUE, Locale.US)!!.over)
        assertEquals("100", spendingShare(Long.MAX_VALUE, Long.MAX_VALUE, Locale.US)!!.percent)
    }
}
