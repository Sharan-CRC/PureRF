package com.purerf.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purerf.app.data.CellTelemetry
import com.purerf.app.data.RfBatteryTelemetry
import com.purerf.app.data.RfUiState
import com.purerf.app.data.SignalQuality
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RF_PANES = listOf("SERVING", "NEIGHBORS", "LOG")

@Composable
fun MainScreen(
    state: RfUiState,
    onRequestPermissions: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onClearLog: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RfPalette.Black)
    ) {
        RfTopBar(
            paneTitle = RF_PANES[pagerState.currentPage],
            modeLabel = state.networkModeLabel,
            hasCell = state.servingCell != null,
            battery = state.battery
        )
        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(RfPalette.Black)
        ) { page ->
            when (page) {
                0 -> ServingPane(state = state, onRequestPermissions = onRequestPermissions, onOpenUsageAccess = onOpenUsageAccess)
                1 -> NeighborsPane(state = state, onRequestPermissions = onRequestPermissions)
                2 -> HandoverLogPane(state = state, onClearLog = onClearLog)
            }
        }

        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)
        RfBottomNav(
            currentPage = pagerState.currentPage,
            onSelectPage = { idx -> scope.launch { pagerState.animateScrollToPage(idx) } }
        )
    }
}

@Composable
private fun RfTopBar(
    paneTitle: String,
    modeLabel: String,
    hasCell: Boolean,
    battery: RfBatteryTelemetry
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(RfPalette.Black)
            .statusBarsPadding()
            .height(52.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (hasCell) RfPalette.Green else RfPalette.Amber)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = paneTitle,
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.8.sp,
                    color = RfPalette.TextPrimary
                )
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = modeLabel,
                style = TextStyle(
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum",
                    letterSpacing = 0.6.sp,
                    color = RfPalette.TextMuted
                )
            )
        }

        val batteryColor = when {
            battery.isCharging -> RfPalette.Green
            battery.percent in 0..10 -> RfPalette.Red
            battery.percent in 11..20 -> RfPalette.Amber
            else -> RfPalette.TextPrimary
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .border(1.dp, RfPalette.SubtleBorder, RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = "BAT",
                style = TextStyle(fontSize = 10.sp, letterSpacing = 0.8.sp, color = RfPalette.TextMuted)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (battery.percent >= 0) {
                    if (battery.isCharging) "${battery.percent}% +" else "${battery.percent}%"
                } else "—%",
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                    color = batteryColor
                )
            )
        }
    }
}

@Composable
private fun RfBottomNav(currentPage: Int, onSelectPage: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(RfPalette.Black)
            .navigationBarsPadding()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RF_PANES.forEachIndexed { index, title ->
            val selected = index == currentPage
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clickable { onSelectPage(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        letterSpacing = 1.4.sp,
                        color = if (selected) RfPalette.TextPrimary else RfPalette.TextMuted
                    )
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(1.5.dp)
                        .background(if (selected) RfPalette.TextPrimary else RfPalette.Black)
                )
            }
        }
    }
}

@Composable
private fun ServingPane(state: RfUiState, onRequestPermissions: () -> Unit, onOpenUsageAccess: () -> Unit) {
    val cell = state.servingCell
    val primaryRsrp = cell?.rsrpDbm ?: cell?.dbm
    val quality = SignalQuality.fromRsrp(primaryRsrp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RfPalette.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        if (!state.permissionsGranted) {
            RfPermissionNotice(onRequestPermissions)
            Spacer(Modifier.height(16.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(cell?.tech?.color ?: RfPalette.TextMuted)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${state.operatorName.uppercase()} · ${cell?.tech?.label ?: "NO CELL"} · ${cell?.bandLabel ?: "—"}",
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.1.sp,
                    color = cell?.tech?.color ?: RfPalette.TextMuted
                )
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = primaryRsrp?.toString() ?: "—",
                style = TextStyle(
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1.8).sp,
                    fontFeatureSettings = "tnum",
                    color = RfPalette.TextPrimary
                )
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "dBm",
                modifier = Modifier.padding(bottom = 12.dp),
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Light, color = RfPalette.TextSecondary)
            )
        }

        Text(
            text = "SIGNAL · ${quality.label}   ·   ${state.networkModeLabel}",
            style = TextStyle(
                fontSize = 12.sp,
                letterSpacing = 0.6.sp,
                color = quality.color
            )
        )

        Spacer(Modifier.height(16.dp))
        RsrpSparkline(
            samples = state.rsrpHistory,
            lineColor = cell?.tech?.color ?: RfPalette.Green,
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .border(1.dp, RfPalette.Hairline, RoundedCornerShape(6.dp))
                .background(RfPalette.Black)
        )

        Spacer(Modifier.height(18.dp))
        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)

        RfSectionLabel("DATA & THROUGHPUT")
        val du = state.dataUsage
        RfDataPairRow(
            "DOWNLINK (DL)",
            formatSpeed(du.rxSpeedBps),
            "UPLINK (UL)",
            formatSpeed(du.txSpeedBps)
        )
        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)
        if (du.hasUsageAccess) {
            RfDataPairRow(
                "MONTH TOTAL (MOBILE)",
                formatBytes(du.monthTotalBytes),
                "DL / UL",
                "${formatBytes(du.monthRxBytes)} / ${formatBytes(du.monthTxBytes)}"
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "MONTH TOTAL (MOBILE)", style = TextStyle(fontSize = 10.sp, letterSpacing = 1.0.sp, color = RfPalette.TextMuted))
                    Spacer(Modifier.height(3.dp))
                    Text(text = "Usage access required", style = TextStyle(fontSize = 13.sp, color = RfPalette.Amber))
                }
                Text(
                    text = "ENABLE",
                    modifier = Modifier
                        .border(1.dp, RfPalette.Amber, RoundedCornerShape(4.dp))
                        .clickable { onOpenUsageAccess() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.0.sp, color = RfPalette.Amber)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)

        RfSectionLabel("SIGNAL QUALITY")
        RfDataPairRow("RSRP", cell?.rsrpDbm?.let { "$it dBm" } ?: "—", "RSRQ", cell?.rsrqDb?.let { "$it dB" } ?: "—")
        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)
        RfDataPairRow("SINR / SNR", cell?.sinrDb?.let { "$it dB" } ?: "—", "RSSI", cell?.rssiDbm?.let { "$it dBm" } ?: "—")
        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)

        RfSectionLabel("SERVING CELL IDENTITY")
        RfDataPairRow("PCI / PSC", cell?.pci?.toString() ?: "—", "CELL ID", cell?.cellId?.toString() ?: "—")
        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)
        RfDataPairRow("TAC / LAC", cell?.tac?.toString() ?: "—", "ARFCN / EARFCN", cell?.earfcnOrArfcn?.toString() ?: "—")
        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)
        val distText = cell?.estimatedDistanceM?.let { "~$it m" } ?: "—"
        RfDataPairRow("TIMING ADVANCE", cell?.timingAdvance?.toString() ?: "—", "EST. TOWER DIST", distText)
        HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)
        RfDataPairRow("MCC / MNC", cell?.operatorMccMnc ?: "—", "NEIGHBORS", "${state.neighborCells.size} cells")
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NeighborsPane(state: RfUiState, onRequestPermissions: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RfPalette.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        if (!state.permissionsGranted) {
            RfPermissionNotice(onRequestPermissions)
            Spacer(Modifier.height(16.dp))
        }

        Text(
            text = "VISIBLE NEIGHBOR CELLS (${state.neighborCells.size})",
            style = TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.4.sp,
                color = RfPalette.TextMuted
            )
        )
        Spacer(Modifier.height(12.dp))

        if (state.neighborCells.isEmpty()) {
            Text(
                text = "No neighboring towers reported by modem yet.",
                style = TextStyle(fontSize = 12.sp, color = RfPalette.TextMuted)
            )
        } else {
            state.neighborCells.forEach { cell ->
                NeighborCellRow(cell)
                HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NeighborCellRow(cell: CellTelemetry) {
    val dbm = cell.rsrpDbm ?: cell.dbm
    val q = SignalQuality.fromRsrp(dbm)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(cell.tech.color)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "${cell.tech.label} · ${cell.bandLabel}",
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = RfPalette.TextPrimary)
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = "PCI ${cell.pci ?: "—"}  ·  ARFCN ${cell.earfcnOrArfcn ?: "—"}  ·  RSRQ ${cell.rsrqDb ?: "—"}",
                style = TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum", color = RfPalette.TextMuted)
            )
        }
        Text(
            text = dbm?.let { "$it dBm" } ?: "—",
            style = TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
                color = q.color
            )
        )
    }
}

@Composable
private fun HandoverLogPane(state: RfUiState, onClearLog: () -> Unit) {
    val sdf = SimpleDateFormat("HH:mm:ss", Locale.US)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RfPalette.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "HANDOVER LOG (${state.handoverLog.size})",
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.4.sp,
                    color = RfPalette.TextMuted
                )
            )
            Text(
                text = "CLEAR",
                modifier = Modifier
                    .border(1.dp, RfPalette.SubtleBorder, RoundedCornerShape(4.dp))
                    .clickable { onClearLog() }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                style = TextStyle(fontSize = 10.sp, letterSpacing = 1.0.sp, color = RfPalette.TextSecondary)
            )
        }
        Spacer(Modifier.height(14.dp))

        if (state.handoverLog.isEmpty()) {
            Text(
                text = "Waiting for cell lock or handover event...",
                style = TextStyle(fontSize = 12.sp, color = RfPalette.TextMuted)
            )
        } else {
            state.handoverLog.forEach { ev ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sdf.format(Date(ev.timestampMs)),
                        style = TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum", color = RfPalette.TextMuted)
                    )
                    Spacer(Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(ev.tech.color)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ev.message,
                        style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum", color = RfPalette.TextPrimary)
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = RfPalette.Hairline)
            }
        }
    }
}

@Composable
private fun RsrpSparkline(
    samples: List<Int>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (samples.size < 2) {
            Text(
                text = "Sampling RSRP history...",
                style = TextStyle(fontSize = 10.sp, color = RfPalette.TextMuted)
            )
            return
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minV = -125f
            val maxV = -55f
            val pad = 10.dp.toPx()
            val w = (size.width - pad * 2).coerceAtLeast(1f)
            val h = (size.height - pad * 2).coerceAtLeast(1f)
            val stepX = w / (samples.size - 1).coerceAtLeast(1)

            val path = Path()
            samples.forEachIndexed { idx, v ->
                val norm = ((v - minV) / (maxV - minV)).coerceIn(0f, 1f)
                val x = pad + idx * stepX
                val y = size.height - pad - norm * h
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Text(
            text = "RSRP dBm",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp),
            style = TextStyle(fontSize = 9.sp, letterSpacing = 0.8.sp, color = RfPalette.TextMuted)
        )
    }
}

@Composable
private fun RfPermissionNotice(onRequestPermissions: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, RfPalette.Amber.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "LOCATION & PHONE PERMISSION",
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.0.sp, color = RfPalette.Amber)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Required by Android to read local cell tower IDs and signal metrics.",
                style = TextStyle(fontSize = 12.sp, color = RfPalette.TextSecondary)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = "GRANT",
            modifier = Modifier
                .border(1.dp, RfPalette.Amber, RoundedCornerShape(4.dp))
                .clickable { onRequestPermissions() }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.0.sp, color = RfPalette.Amber)
        )
    }
}

@Composable
private fun RfDataPairRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = leftLabel, style = TextStyle(fontSize = 10.sp, letterSpacing = 1.0.sp, color = RfPalette.TextMuted))
            Spacer(Modifier.height(3.dp))
            Text(text = leftValue, style = TextStyle(fontSize = 16.sp, fontFeatureSettings = "tnum", color = RfPalette.TextPrimary))
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(text = rightLabel, style = TextStyle(fontSize = 10.sp, letterSpacing = 1.0.sp, color = RfPalette.TextMuted))
            Spacer(Modifier.height(3.dp))
            Text(text = rightValue, style = TextStyle(fontSize = 16.sp, fontFeatureSettings = "tnum", color = RfPalette.TextPrimary))
        }
    }
}

@Composable
private fun RfSectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.4.sp, color = RfPalette.TextMuted)
    )
}

private fun formatSpeed(bytesPerSec: Double): String {
    val kbps = (bytesPerSec * 8.0) / 1000.0
    return when {
        kbps >= 1000.0 -> "%.2f Mbps".format(kbps / 1000.0)
        kbps >= 1.0 -> "%.0f kbps".format(kbps)
        else -> "0 kbps"
    }
}

private fun formatBytes(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    val mb = bytes / (1024.0 * 1024.0)
    return when {
        gb >= 1.0 -> "%.2f GB".format(gb)
        mb >= 1.0 -> "%.1f MB".format(mb)
        else -> "${(bytes / 1024L).coerceAtLeast(0L)} KB"
    }
}
