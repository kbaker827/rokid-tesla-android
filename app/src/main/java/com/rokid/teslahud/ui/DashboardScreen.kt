package com.rokid.teslahud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rokid.teslahud.data.*
import com.rokid.teslahud.viewmodel.TeslaViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(vm: TeslaViewModel) {
    val appState      by vm.appState.collectAsState()
    val vehicles      by vm.vehicles.collectAsState()
    val selectedVehicle by vm.selectedVehicle.collectAsState()
    val vehicleData   by vm.vehicleData.collectAsState()
    val lastUpdated   by vm.lastUpdated.collectAsState()
    val recentAlerts  by vm.recentAlerts.collectAsState()
    val glassesCount  by vm.glassesClientCount.collectAsState()
    val settings      by vm.settings.collectAsState()
    val commandInFlight by vm.commandInFlight.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tesla HUD") },
                actions = {
                    if (appState == AppState.Polling || appState == AppState.Waking ||
                        appState == AppState.LoadingVehicles) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp).padding(end = 8.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(
                            onClick = { vm.refreshDataManual() },
                            enabled = selectedVehicle?.isOnline == true
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (!settings.hasToken) {
            NoTokenView(modifier = Modifier.padding(padding))
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Vehicle picker
            if (vehicles.size > 1) {
                item {
                    VehiclePicker(
                        vehicles = vehicles,
                        selected = selectedVehicle,
                        onSelect = { vm.selectVehicle(it) }
                    )
                }
            }

            // Status card
            selectedVehicle?.let { v ->
                item { VehicleStatusCard(v, appState) { vm.wakeVehicle() } }
            }

            // Error
            if (appState is AppState.Error) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null,
                                tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(8.dp))
                            Text((appState as AppState.Error).message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            vehicleData?.let { data ->
                // Battery
                item { BatteryCard(data.chargeState) }
                // Climate
                item { ClimateCard(data.climateState) }
                // Status
                item { VehicleStateCard(data.driveState, data.vehicleState) }
                // Commands
                item { CommandCard(data, vm, commandInFlight) }
            }

            // Glasses
            item {
                GlassesStatusCard(glassesCount, lastUpdated)
            }

            // Recent alerts
            if (recentAlerts.isNotEmpty()) {
                item {
                    Card {
                        Column(Modifier.padding(12.dp)) {
                            Text("Recent Alerts", style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            recentAlerts.take(5).forEach { alert ->
                                Text(alert, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── No token view ──────────────────────────────────────────────────────────────

@Composable
fun NoTokenView(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.VpnKey, contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Text("No Access Token", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("Enter your Tesla API token in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ── Vehicle picker ─────────────────────────────────────────────────────────────

@Composable
fun VehiclePicker(
    vehicles: List<TeslaVehicle>,
    selected: TeslaVehicle?,
    onSelect: (TeslaVehicle) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Card {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it }
        ) {
            OutlinedTextField(
                value = selected?.displayName ?: "Select vehicle",
                onValueChange = {},
                readOnly = true,
                label = { Text("Vehicle") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth().padding(12.dp)
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                vehicles.forEach { v ->
                    DropdownMenuItem(
                        text = { Text("${v.displayName} — ${v.stateLabel}") },
                        onClick = { onSelect(v); expanded = false }
                    )
                }
            }
        }
    }
}

// ── Vehicle status card ────────────────────────────────────────────────────────

@Composable
fun VehicleStatusCard(vehicle: TeslaVehicle, appState: AppState, onWake: () -> Unit) {
    Card {
        Row(
            Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (vehicle.isOnline) Icons.Default.CheckCircle else Icons.Default.Bedtime,
                contentDescription = null,
                tint = if (vehicle.isOnline) Color(0xFF4CAF50) else Color(0xFFFFA726),
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(vehicle.displayName, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Text(vehicle.vin, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!vehicle.isOnline) {
                Button(onClick = onWake, enabled = appState != AppState.Waking) {
                    Text(if (appState == AppState.Waking) "Waking…" else "Wake")
                }
            } else {
                Text(vehicle.stateLabel, color = Color(0xFF4CAF50),
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

// ── Battery card ───────────────────────────────────────────────────────────────

@Composable
fun BatteryCard(c: ChargeState) {
    Card {
        Column(Modifier.padding(16.dp)) {
            Text("Battery & Charging", style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${c.batteryLevel}%",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (c.batteryLevel < 20) MaterialTheme.colorScheme.error else Color(0xFF4CAF50))
                Spacer(Modifier.width(16.dp))
                Text(c.rangeFormatted,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { c.batteryLevel / 100f },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = when {
                    c.batteryLevel < 20 -> MaterialTheme.colorScheme.error
                    c.batteryLevel < 50 -> Color(0xFFFFA726)
                    else -> Color(0xFF4CAF50)
                }
            )
            Spacer(Modifier.height(12.dp))

            InfoRow("Status", c.chargingState)
            if (c.chargingState == "Charging") {
                InfoRow("Charge rate", c.chargeRateFormatted)
                InfoRow("ETA",         c.etaFormatted)
                InfoRow("Energy added", "%.1f kWh".format(c.chargeEnergyAdded))
            }
        }
    }
}

// ── Climate card ───────────────────────────────────────────────────────────────

@Composable
fun ClimateCard(cl: ClimateState) {
    Card {
        Column(Modifier.padding(16.dp)) {
            Text("Climate", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            cl.insideTempF?.let  { InfoRow("Inside",  it) }
            cl.outsideTempF?.let { InfoRow("Outside", it) }
            InfoRow("HVAC", if (cl.isClimateOn) "On" else "Off")
        }
    }
}

// ── Vehicle state card ─────────────────────────────────────────────────────────

@Composable
fun VehicleStateCard(d: DriveState, vs: VehicleState) {
    Card {
        Column(Modifier.padding(16.dp)) {
            Text("Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            InfoRow("Odometer", vs.odometerFormatted)
            InfoRow("Doors", if (vs.locked) "🔒 Locked" else "🔓 Unlocked")
            if (d.isDriving) {
                InfoRow("Speed", d.speedFormatted)
                InfoRow("Gear",  d.gearLabel)
            }
            if (vs.sentryMode) InfoRow("Sentry", "Active")
        }
    }
}

// ── Command card ───────────────────────────────────────────────────────────────

@Composable
fun CommandCard(data: TeslaVehicleData, vm: TeslaViewModel, busy: Boolean) {
    Card {
        Column(Modifier.padding(16.dp)) {
            Text("Commands", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            val locked  = data.vehicleState.locked
            val climOn  = data.climateState.isClimateOn

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CommandChip(if (locked) "Unlock" else "Lock",
                    if (locked) Icons.Default.LockOpen else Icons.Default.Lock,
                    busy) { vm.toggleLock() }
                CommandChip(if (climOn) "Stop Climate" else "Start Climate",
                    if (climOn) Icons.Default.AcUnit else Icons.Default.Thermostat,
                    busy) { vm.toggleClimate() }
                CommandChip("Honk",    Icons.Default.VolumeUp,    busy) { vm.honkHorn() }
                CommandChip("Flash",   Icons.Default.FlashOn,     busy) { vm.flashLights() }
                CommandChip("Charge Port", Icons.Default.EvStation, busy) { vm.openChargePort() }
            }
        }
    }
}

@Composable
fun CommandChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                busy: Boolean, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, Modifier.size(18.dp)) },
        enabled = !busy
    )
}

// ── Glasses status ─────────────────────────────────────────────────────────────

@Composable
fun GlassesStatusCard(clientCount: Int, lastUpdated: Long?) {
    Card {
        Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Visibility, contentDescription = null,
                tint = if (clientCount > 0) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Glasses  TCP :8092", style = MaterialTheme.typography.bodyMedium)
                Text("$clientCount client(s) connected",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (clientCount > 0) Color(0xFF4CAF50)
                    else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            lastUpdated?.let {
                val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                Text(fmt.format(Date(it)), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ── Reusable row ──────────────────────────────────────────────────────────────

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
