package com.foleyit.itflow.ui.screens.assets

/** "Dell OptiPlex 7010 · Desktop", leaving out whatever the server did not send. */
internal fun assetModelLine(make: String?, model: String?, type: String?): String {
    val device = listOf(make, model).filter { !it.isNullOrBlank() }.joinToString(" ")
    return listOf(device, type.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
}

/**
 * Whether a warranty date has passed. Server dates are `yyyy-MM-dd`, so they compare as text; the
 * last day of the warranty still counts as covered. [today] is the phone's date.
 */
internal fun isWarrantyExpired(warrantyExpire: String?, today: String): Boolean =
    !warrantyExpire.isNullOrBlank() && !warrantyExpire.startsWith("0000") && warrantyExpire.take(10) < today
