package com.personalfinance.tracker.ui.charts

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryRingTest {
    @Test fun anglesRepresentSharesOfTheWhole() {
        assertEquals(36f, categorySweepAngle(.1f), .001f)
        assertEquals(180f, categorySweepAngle(.5f), .001f)
        assertEquals(360f, categorySweepAngle(1.2f), .001f)
    }

    @Test fun missingOrNegativeSharesDoNotDrawAnArc() {
        assertEquals(0f, categorySweepAngle(Float.NaN), .001f)
        assertEquals(0f, categorySweepAngle(-.2f), .001f)
    }
}
