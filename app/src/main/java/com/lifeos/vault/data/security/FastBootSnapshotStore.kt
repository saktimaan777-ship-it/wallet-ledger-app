package com.lifeos.vault.data.security

import android.content.Context

data class DashboardFastSnapshot(
    val totalSpend: Double,
    val totalIncome: Double,
    val cashBalance: Double,
    val pendingUdhar: Double,
    val pendingRefunds: Double,
    val appLockEnabled: Boolean,
    val selectedLanguageTag: String
)

/**
 * Tiny ~200-byte synchronous snapshot store so Dashboard Frame 1 renders in <50ms
 * before Room SQLite and Hardware Keystore finish warming up asynchronously.
 */
class FastBootSnapshotStore(context: Context) {
    private val prefs = context.getSharedPreferences("lifeos_fast_boot_snap", Context.MODE_PRIVATE)

    fun readSnapshot(defaultLangTag: String): DashboardFastSnapshot {
        return DashboardFastSnapshot(
            totalSpend = java.lang.Double.longBitsToDouble(prefs.getLong("spend", 0L)),
            totalIncome = java.lang.Double.longBitsToDouble(prefs.getLong("income", 0L)),
            cashBalance = java.lang.Double.longBitsToDouble(prefs.getLong("cash", 0L)),
            pendingUdhar = java.lang.Double.longBitsToDouble(prefs.getLong("udhar", 0L)),
            pendingRefunds = java.lang.Double.longBitsToDouble(prefs.getLong("refunds", 0L)),
            appLockEnabled = prefs.getBoolean("app_lock", false),
            selectedLanguageTag = prefs.getString("lang_tag", null) ?: defaultLangTag
        )
    }

    fun writeSummarySnapshot(
        totalSpend: Double,
        totalIncome: Double,
        cashBalance: Double,
        pendingUdhar: Double,
        pendingRefunds: Double
    ) {
        prefs.edit()
            .putLong("spend", java.lang.Double.doubleToRawLongBits(totalSpend))
            .putLong("income", java.lang.Double.doubleToRawLongBits(totalIncome))
            .putLong("cash", java.lang.Double.doubleToRawLongBits(cashBalance))
            .putLong("udhar", java.lang.Double.doubleToRawLongBits(pendingUdhar))
            .putLong("refunds", java.lang.Double.doubleToRawLongBits(pendingRefunds))
            .apply()
    }

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("app_lock", enabled).apply()
    }

    fun setSelectedLanguageTag(tag: String) {
        prefs.edit().putString("lang_tag", tag).apply()
    }
}
