package com.rokid.teslahud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rokid.teslahud.data.GlassesFormat
import com.rokid.teslahud.viewmodel.TeslaViewModel
import kotlinx.coroutines.launch

@Composable
fun GlassesPreviewScreen(vm: TeslaViewModel) {
    val settings        by vm.settings.collectAsState()
    val vehicleData     by vm.vehicleData.collectAsState()
    val selectedVehicle by vm.selectedVehicle.collectAsState()
    val glassesCount    by vm.glassesClientCount.collectAsState()
    val scope           = rememberCoroutineScope()

    val previewLines: List<String> = remember(vehicleData, selectedVehicle, settings.glassesFormat) {
        val data    = vehicleData    ?: return@remember listOf("No vehicle data — refresh or wake vehicle")
        val vehicle = selectedVehicle ?: return@remember listOf("No vehicle selected")
        val c  = data.chargeState
        val cl = data.climateState
        val d  = data.driveState
        val vs = data.vehicleState

        when (settings.glassesFormat) {
            GlassesFormat.COMPACT -> {
                val parts = mutableListOf("${c.batteryLevel}%  ${c.rangeFormatted}")
                if (c.chargingState == "Charging") parts.add("⚡ ${c.chargeRateFormatted}")
                else parts.add(c.chargingState)
                if (d.isDriving) parts.add(d.speedFormatted)
                else cl.insideTempF?.let { if (cl.isClimateOn) parts.add("🌡 $it") }
                listOf(parts.joinToString("  |  "))
            }
            GlassesFormat.DETAILED -> {
                val lines = mutableListOf(vehicle.displayName)
                lines.add("🔋 ${c.batteryLevel}%  ${c.rangeFormatted}  ${c.chargingState}")
                if (c.chargingState == "Charging") lines.add("⚡ ${c.chargeRateFormatted}  ${c.etaFormatted}")
                if (d.isDriving) lines.add("🚗 ${d.speedFormatted}  Gear: ${d.gearLabel}")
                val inside  = cl.insideTempF
                val outside = cl.outsideTempF
                if (inside != null && outside != null)
                    lines.add("${if (cl.isClimateOn) "🌡 On" else "🌡 Off"}  In:$inside  Out:$outside")
                lines.add("${if (vs.locked) "🔒 Locked" else "🔓 Unlocked"}  ${vs.odometerFormatted}")
                lines
            }
            GlassesFormat.MINIMAL -> {
                val chg = if (c.chargingState == "Charging") " ⚡" else ""
                listOf("${c.batteryLevel}%  ${c.rangeFormatted}$chg")
            }
        }
    }

    val rawJson = remember(previewLines, selectedVehicle) {
        val vName = selectedVehicle?.displayName ?: ""
        "{\n  \"type\": \"vehicle\",\n  \"vehicle\": \"$vName\",\n  \"text\": \"${previewLines.joinToString("\\n")}\"\n}"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Glasses Preview", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // Format selector
        Card {
            Column(Modifier.padding(12.dp)) {
                Text("Display Format", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    GlassesFormat.entries.forEachIndexed { idx, fmt ->
                        SegmentedButton(
                            selected = settings.glassesFormat == fmt,
                            onClick = { scope.launch { vm.settingsStore.setGlassesFormat(fmt) } },
                            shape = SegmentedButtonDefaults.itemShape(idx, GlassesFormat.entries.size)
                        ) {
                            Text(fmt.label)
                        }
                    }
                }
            }
        }

        // Glasses mockup
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f)
                .background(Color.Black, RoundedCornerShape(10.dp))
                .border(1.dp, Color.Gray.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                .padding(12.dp)
        ) {
            Column {
                if (previewLines.isEmpty()) {
                    Text("No data", color = Color.Gray, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                } else {
                    previewLines.forEach { line ->
                        Text(line, color = Color(0xFF00FF00),
                            fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                            maxLines = 2)
                    }
                }
            }
        }

        // Connection status
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(
                if (glassesCount > 0) Color(0xFF4CAF50) else Color.Gray,
                RoundedCornerShape(4.dp)
            ))
            Spacer(Modifier.width(8.dp))
            Text("TCP :8092  —  $glassesCount client(s) connected",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Raw JSON
        Card {
            Column(Modifier.padding(12.dp)) {
                Text("Raw JSON (sent to glasses)", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.horizontalScroll(rememberScrollState())) {
                    Text(rawJson, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        }
    }
}
