package com.purerf.app.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import java.util.Calendar
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellIdentityGsm
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellIdentityWcdma
import android.telephony.CellSignalStrengthGsm
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.CellSignalStrengthWcdma
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class RfTelemetryManager(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(RfUiState())
    val state: StateFlow<RfUiState> = _state.asStateFlow()

    private var isStarted = false
    private var batteryRegistered = false
    private var lastServingSignature: String? = null
    private var lastRxBytes: Long? = null
    private var lastTxBytes: Long? = null
    private var lastTrafficTimeMs: Long? = null
    private var lastMonthQueryMs: Long = 0L
    private var cachedMonthRx: Long = 0L
    private var cachedMonthTx: Long = 0L
    private val networkStatsManager =
        context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!isStarted) return
            pollRadioState()
            mainHandler.postDelayed(this, 1500L)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val pct = if (level >= 0 && scale > 0) (level * 100f / scale).toInt().coerceIn(0, 100) else -1
            _state.update { it.copy(battery = RfBatteryTelemetry(pct, charging)) }
        }
    }

    fun hasPermissions(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val phone = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        return fine && phone
    }

    fun start() {
        if (isStarted) return
        isStarted = true
        registerBatteryReceiver()
        _state.update { it.copy(permissionsGranted = hasPermissions()) }
        mainHandler.post(pollRunnable)
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        mainHandler.removeCallbacks(pollRunnable)
        unregisterBatteryReceiver()
    }

    fun onPermissionResult() {
        _state.update { it.copy(permissionsGranted = hasPermissions()) }
        if (hasPermissions()) {
            pollRadioState()
        }
    }


    fun hasUsageAccess(): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun sampleDataUsage(): DataUsageTelemetry {
        val nowElapsed = SystemClock.elapsedRealtime()
        val rx = TrafficStats.getMobileRxBytes().takeIf { it != TrafficStats.UNSUPPORTED.toLong() }
            ?: TrafficStats.getTotalRxBytes().takeIf { it != TrafficStats.UNSUPPORTED.toLong() }
        val tx = TrafficStats.getMobileTxBytes().takeIf { it != TrafficStats.UNSUPPORTED.toLong() }
            ?: TrafficStats.getTotalTxBytes().takeIf { it != TrafficStats.UNSUPPORTED.toLong() }

        var rxSpeed = 0.0
        var txSpeed = 0.0
        val prevRx = lastRxBytes
        val prevTx = lastTxBytes
        val prevTime = lastTrafficTimeMs
        if (rx != null && tx != null && prevRx != null && prevTx != null && prevTime != null) {
            val dtSec = ((nowElapsed - prevTime) / 1000.0).coerceAtLeast(0.1)
            if (rx >= prevRx) rxSpeed = (rx - prevRx) / dtSec
            if (tx >= prevTx) txSpeed = (tx - prevTx) / dtSec
        }
        if (rx != null && tx != null) {
            lastRxBytes = rx
            lastTxBytes = tx
            lastTrafficTimeMs = nowElapsed
        }

        val usageGranted = hasUsageAccess()
        val nowWall = System.currentTimeMillis()
        if (usageGranted && networkStatsManager != null && (nowWall - lastMonthQueryMs >= 10_000L || lastMonthQueryMs == 0L)) {
            lastMonthQueryMs = nowWall
            try {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val startMs = cal.timeInMillis
                @Suppress("DEPRECATION")
                val bucket = networkStatsManager.querySummaryForDevice(
                    ConnectivityManager.TYPE_MOBILE,
                    null,
                    startMs,
                    nowWall
                )
                cachedMonthRx = bucket.rxBytes.coerceAtLeast(0L)
                cachedMonthTx = bucket.txBytes.coerceAtLeast(0L)
            } catch (_: Exception) {
                // Keep previous cached values
            }
        }

        return DataUsageTelemetry(
            rxSpeedBps = rxSpeed,
            txSpeedBps = txSpeed,
            monthTotalBytes = cachedMonthRx + cachedMonthTx,
            monthRxBytes = cachedMonthRx,
            monthTxBytes = cachedMonthTx,
            hasUsageAccess = usageGranted
        )
    }

    fun clearHandoverLog() {
        _state.update { it.copy(handoverLog = emptyList()) }
    }

    @SuppressLint("MissingPermission")
    private fun pollRadioState() {
        val granted = hasPermissions()
        if (!granted) {
            _state.update { it.copy(permissionsGranted = false) }
            return
        }

        val operator = telephonyManager.networkOperatorName?.takeIf { it.isNotBlank() } ?: "No Operator"
        val dataNetType = try {
            telephonyManager.dataNetworkType
        } catch (_: SecurityException) {
            TelephonyManager.NETWORK_TYPE_UNKNOWN
        }

        val allCells = try {
            telephonyManager.allCellInfo ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }

        val parsed = allCells.mapNotNull { parseCellInfo(it) }
        val serving = parsed.firstOrNull { it.isRegistered } ?: parsed.firstOrNull()
        val neighbors = parsed
            .filter { it !== serving }
            .sortedByDescending { it.rsrpDbm ?: it.dbm ?: Int.MIN_VALUE }

        val hasNrServing = serving?.tech == RadioTech.NR_5G
        val hasLteServing = serving?.tech == RadioTech.LTE_4G
        val is5gSa = hasNrServing && dataNetType == TelephonyManager.NETWORK_TYPE_NR
        val is5gNsa = hasLteServing && (
            neighbors.any { it.tech == RadioTech.NR_5G && it.isRegistered } ||
                dataNetType == TelephonyManager.NETWORK_TYPE_NR
            )

        val modeLabel = when {
            is5gSa -> "5G SA"
            is5gNsa -> "5G NSA"
            else -> networkTypeLabel(dataNetType)
        }

        val dataUsageSnap = sampleDataUsage()
        val nowMs = System.currentTimeMillis()
        val signature = serving?.let {
            "${it.tech.label}|${it.cellId ?: "-"}|${it.pci ?: "-"}|${it.bandLabel}"
        }

        val newLogEvents = mutableListOf<HandoverEvent>()
        if (signature != null && signature != lastServingSignature) {
            if (lastServingSignature != null) {
                val msg = "${serving.tech.label} ${serving.bandLabel} · PCI ${serving.pci ?: "—"} · CID ${serving.cellId ?: "—"}"
                newLogEvents.add(HandoverEvent(nowMs, msg, serving.tech))
            } else {
                val msg = "LOCKED ${serving.tech.label} ${serving.bandLabel} · PCI ${serving.pci ?: "—"}"
                newLogEvents.add(HandoverEvent(nowMs, msg, serving.tech))
            }
            lastServingSignature = signature
        }

        _state.update { current ->
            val rsrpVal = serving?.rsrpDbm ?: serving?.dbm
            val updatedHistory = if (rsrpVal != null && rsrpVal in -150..-30) {
                (current.rsrpHistory + rsrpVal).takeLast(90)
            } else {
                current.rsrpHistory
            }
            val updatedLog = (newLogEvents + current.handoverLog).take(60)
            current.copy(
                permissionsGranted = true,
                operatorName = operator,
                networkModeLabel = modeLabel,
                is5gNsa = is5gNsa,
                is5gSa = is5gSa,
                servingCell = serving,
                neighborCells = neighbors,
                rsrpHistory = updatedHistory,
                handoverLog = updatedLog,
                dataUsage = dataUsageSnap,
                lastUpdatedMs = nowMs
            )
        }
    }

    private fun parseCellInfo(info: CellInfo): CellTelemetry? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && info is CellInfoNr -> {
            val id = info.cellIdentity as CellIdentityNr
            val sig = info.cellSignalStrength as CellSignalStrengthNr
            val nci = id.nci.takeIf { it != CellInfo.UNAVAILABLE_LONG }
            val pci = id.pci.takeIf { it != CellInfo.UNAVAILABLE }
            val tac = id.tac.takeIf { it != CellInfo.UNAVAILABLE }
            val arfcn = id.nrarfcn.takeIf { it != CellInfo.UNAVAILABLE }
            val rsrp = sig.ssRsrp.takeIf { it != CellInfo.UNAVAILABLE && it in -156..-30 }
            val rsrq = sig.ssRsrq.takeIf { it != CellInfo.UNAVAILABLE }
            val sinr = sig.ssSinr.takeIf { it != CellInfo.UNAVAILABLE }
            val mccMnc = "${id.mccString ?: ""}${id.mncString ?: ""}".takeIf { it.isNotBlank() }
            CellTelemetry(
                tech = RadioTech.NR_5G,
                isRegistered = info.isRegistered,
                cellId = nci,
                pci = pci,
                tac = tac,
                earfcnOrArfcn = arfcn,
                bandLabel = nrBandFromArfcn(arfcn),
                rsrpDbm = rsrp,
                rsrqDb = rsrq,
                sinrDb = sinr,
                rssiDbm = null,
                timingAdvance = null,
                operatorMccMnc = mccMnc,
                dbm = sig.dbm.takeIf { it != CellInfo.UNAVAILABLE }
            )
        }

        info is CellInfoLte -> {
            val id: CellIdentityLte = info.cellIdentity
            val sig: CellSignalStrengthLte = info.cellSignalStrength
            val ci = id.ci.takeIf { it != CellInfo.UNAVAILABLE }?.toLong()
            val pci = id.pci.takeIf { it != CellInfo.UNAVAILABLE }
            val tac = id.tac.takeIf { it != CellInfo.UNAVAILABLE }
            val earfcn = id.earfcn.takeIf { it != CellInfo.UNAVAILABLE }
            val rsrp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                sig.rsrp.takeIf { it != CellInfo.UNAVAILABLE && it in -150..-30 }
            } else null
            val rsrq = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                sig.rsrq.takeIf { it != CellInfo.UNAVAILABLE }
            } else null
            val sinr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                sig.rssnr.takeIf { it != CellInfo.UNAVAILABLE && it in -30..50 }
            } else null
            val rssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                sig.rssi.takeIf { it != CellInfo.UNAVAILABLE }
            } else null
            val ta = sig.timingAdvance.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
            val mccMnc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                "${id.mccString ?: ""}${id.mncString ?: ""}".takeIf { it.isNotBlank() }
            } else null
            CellTelemetry(
                tech = RadioTech.LTE_4G,
                isRegistered = info.isRegistered,
                cellId = ci,
                pci = pci,
                tac = tac,
                earfcnOrArfcn = earfcn,
                bandLabel = lteBandFromEarfcn(earfcn),
                rsrpDbm = rsrp,
                rsrqDb = rsrq,
                sinrDb = sinr,
                rssiDbm = rssi,
                timingAdvance = ta,
                operatorMccMnc = mccMnc,
                dbm = sig.dbm.takeIf { it != CellInfo.UNAVAILABLE }
            )
        }

        info is CellInfoWcdma -> {
            val id: CellIdentityWcdma = info.cellIdentity
            val sig: CellSignalStrengthWcdma = info.cellSignalStrength
            val cid = id.cid.takeIf { it != CellInfo.UNAVAILABLE }?.toLong()
            val psc = id.psc.takeIf { it != CellInfo.UNAVAILABLE }
            val lac = id.lac.takeIf { it != CellInfo.UNAVAILABLE }
            val uarfcn = id.uarfcn.takeIf { it != CellInfo.UNAVAILABLE }
            CellTelemetry(
                tech = RadioTech.WCDMA_3G,
                isRegistered = info.isRegistered,
                cellId = cid,
                pci = psc,
                tac = lac,
                earfcnOrArfcn = uarfcn,
                bandLabel = uarfcn?.let { "U$it" } ?: "3G",
                rsrpDbm = null,
                rsrqDb = null,
                sinrDb = null,
                rssiDbm = sig.dbm.takeIf { it != CellInfo.UNAVAILABLE },
                timingAdvance = null,
                operatorMccMnc = null,
                dbm = sig.dbm.takeIf { it != CellInfo.UNAVAILABLE }
            )
        }

        info is CellInfoGsm -> {
            val id: CellIdentityGsm = info.cellIdentity
            val sig: CellSignalStrengthGsm = info.cellSignalStrength
            val cid = id.cid.takeIf { it != CellInfo.UNAVAILABLE }?.toLong()
            val lac = id.lac.takeIf { it != CellInfo.UNAVAILABLE }
            val arfcn = id.arfcn.takeIf { it != CellInfo.UNAVAILABLE }
            val ta = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                sig.timingAdvance.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
            } else null
            CellTelemetry(
                tech = RadioTech.GSM_2G,
                isRegistered = info.isRegistered,
                cellId = cid,
                pci = null,
                tac = lac,
                earfcnOrArfcn = arfcn,
                bandLabel = arfcn?.let { "CH $it" } ?: "2G",
                rsrpDbm = null,
                rsrqDb = null,
                sinrDb = null,
                rssiDbm = sig.dbm.takeIf { it != CellInfo.UNAVAILABLE },
                timingAdvance = ta,
                operatorMccMnc = null,
                dbm = sig.dbm.takeIf { it != CellInfo.UNAVAILABLE }
            )
        }

        else -> null
    }

    private fun networkTypeLabel(type: Int): String = when (type) {
        TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
        TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
        TelephonyManager.NETWORK_TYPE_HSPAP,
        TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS"
        TelephonyManager.NETWORK_TYPE_EDGE -> "2G EDGE"
        TelephonyManager.NETWORK_TYPE_GPRS -> "2G GPRS"
        else -> "UNKNOWN"
    }

    private fun lteBandFromEarfcn(earfcn: Int?): String = when (earfcn) {
        null -> "LTE"
        in 0..599 -> "B1"
        in 1200..1949 -> "B3"
        in 2400..2649 -> "B5"
        in 3450..3799 -> "B8"
        in 38650..39649 -> "B40"
        in 39650..41589 -> "B41"
        in 9210..9659 -> "B28"
        else -> "EARFCN $earfcn"
    }

    private fun nrBandFromArfcn(arfcn: Int?): String = when (arfcn) {
        null -> "NR"
        in 620000..653333 -> "n78"
        in 151600..160600 -> "n28"
        in 422000..434000 -> "n1"
        in 361000..376000 -> "n3"
        in 499200..537999 -> "n41"
        in 2054166..2104165 -> "n258"
        else -> "NR $arfcn"
    }

    private fun registerBatteryReceiver() {
        if (batteryRegistered) return
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = context.registerReceiver(batteryReceiver, filter)
        sticky?.let { batteryReceiver.onReceive(context, it) }
        batteryRegistered = true
    }

    private fun unregisterBatteryReceiver() {
        if (!batteryRegistered) return
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
            // Already unregistered
        }
        batteryRegistered = false
    }
}
