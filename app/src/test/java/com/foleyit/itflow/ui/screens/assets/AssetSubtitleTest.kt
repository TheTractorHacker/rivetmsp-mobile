package com.foleyit.itflow.ui.screens.assets

import org.junit.Assert.assertEquals
import org.junit.Test

class AssetSubtitleTest {
    @Test fun `type, then make and model`() {
        assertEquals("Desktop · Dell OptiPlex 7010", assetSubtitle("Desktop", "Dell", "OptiPlex 7010"))
    }

    @Test fun `missing parts are left out`() {
        assertEquals("Laptop", assetSubtitle("Laptop", null, " "))
        assertEquals("Latitude", assetSubtitle(null, "", "Latitude"))
    }
}
