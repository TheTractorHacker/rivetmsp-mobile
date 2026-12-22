package com.foleyit.itflow.ui.screens.assets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetTextTest {
    @Test
    fun modelLineLeavesOutMissingParts() {
        assertEquals("Dell OptiPlex 7010 · Desktop", assetModelLine("Dell", "OptiPlex 7010", "Desktop"))
        assertEquals("Desktop", assetModelLine(null, "", "Desktop"))
        assertEquals("Dell", assetModelLine("Dell", null, null))
        assertEquals("", assetModelLine(null, null, null))
    }

    @Test
    fun warrantyExpiresAfterItsLastDay() {
        assertTrue(isWarrantyExpired("2026-12-20", "2026-12-21"))
        assertFalse(isWarrantyExpired("2026-12-21", "2026-12-21"))
        assertFalse(isWarrantyExpired("2027-01-01", "2026-12-21"))
        assertFalse(isWarrantyExpired("", "2026-12-21"))
        assertFalse(isWarrantyExpired(null, "2026-12-21"))
        assertFalse(isWarrantyExpired("0000-00-00", "2026-12-21"))
    }
}
