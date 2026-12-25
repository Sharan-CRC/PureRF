package com.purerf.app.data

import androidx.compose.ui.graphics.Color

enum class RadioTech(val label: String, val color: Color) {
    NR_5G("5G NR", Color(0xFF4ADE80)),
    LTE_4G("4G LTE", Color(0xFF60A5FA)),
    WCDMA_3G("3G WCDMA", Color(0xFFFBBF24)),
    GSM_2G("2G GSM", Color(0xFFFB923C)),
    UNKNOWN("OTHER", Color(0xFFA3A3A3))
}

enum class SignalQuality(val label: String, val color: Color) {
    EXCELLENT("EXCELLENT", Color(0xFF4ADE80)),
    GOOD("GOOD", Color(0xFF4ADE80)),
    FAIR("FAIR", Color(0xFFFBBF24)),
    POOR("POOR", Color(0xFFFB923C)),
    CRITICAL("CRITICAL", Color(0xFFF87171)),
    UNKNOWN("—", Color(0xFF636363));

    companion object {
        fun fromRsrp(rsrpDbm: Int?): SignalQuality = when {
            rsrpDbm == null -> UNKNOWN
            rsrpDbm >= -80 -> EXCELLENT
            rsrpDbm >= -90 -> GOOD
            rsrpDbm >= -100 -> FAIR
            rsrpDbm >= -110 -> POOR
            else -> CRITICAL
        }
    }
}

data class CellTelemetry(
    val tech: RadioTech,
    val isRegistered: Boolean,
    val cellId: Long?,
    val pci: Int?,
    val tac: Int?,
    val earfcnOrArfcn: Int?,
    val bandLabel: String,
    val rsrpDbm: Int?,
    val rsrqDb: Int?,
    val sinrDb: Int?,
    val rssiDbm: Int?,
    val timingAdvance: Int?,
    val operatorMccMnc: String?,
    val dbm: Int?
) {
    val estimatedDistanceM: Int?
        get() {
            val ta = timingAdvance ?: return null
            if (ta < 0) return null
            return when (tech) {
                RadioTech.LTE_4G -> ta * 78 // 1 TA step ≈ 78.12 m in LTE
                RadioTech.GSM_2G -> ta * 554 // 1 TA step ≈ 554 m in GSM
                else -> null
            }
        }
}

data class HandoverEvent(
    val timestampMs: Long,
    val message: String,
    val tech: RadioTech
)

data class RfBatteryTelemetry(
    val percent: Int = -1,
    val isCharging: Boolean = false
)


data class DataUsageTelemetry(
    val rxSpeedBps: Double = 0.0,
    val txSpeedBps: Double = 0.0,
    val monthTotalBytes: Long = 0L,
    val monthRxBytes: Long = 0L,
    val monthTxBytes: Long = 0L,
    val hasUsageAccess: Boolean = false
)

data class RfUiState(
    val permissionsGranted: Boolean = false,
    val operatorName: String = "—",
    val networkModeLabel: String = "WAITING",
    val is5gNsa: Boolean = false,
    val is5gSa: Boolean = false,
    val servingCell: CellTelemetry? = null,
    val neighborCells: List<CellTelemetry> = emptyList(),
    val rsrpHistory: List<Int> = emptyList(),
    val handoverLog: List<HandoverEvent> = emptyList(),
    val battery: RfBatteryTelemetry = RfBatteryTelemetry(),
    val dataUsage: DataUsageTelemetry = DataUsageTelemetry(),
    val lastUpdatedMs: Long = 0L
)
