package com.rokid.teslahud.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.rokid.teslahud.data.TeslaRegion
import com.rokid.teslahud.viewmodel.TeslaViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: TeslaViewModel) {
    val settings = vm.settings.collectAsState().value
    val scope    = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    var showToken   by remember { mutableStateOf(false) }
    var showRefresh by remember { mutableStateOf(false) }
    var accessTokenDraft  by remember(settings.accessToken)  { mutableStateOf(settings.accessToken) }
    var refreshTokenDraft by remember(settings.refreshToken) { mutableStateOf(settings.refreshToken) }
    var regionExpanded by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // ── Authentication ────────────────────────────────────────────────────
        SettingsSection("Tesla Authentication") {
            // Access token
            OutlinedTextField(
                value = accessTokenDraft,
                onValueChange = { accessTokenDraft = it },
                label = { Text("Access Token") },
                placeholder = { Text("ey…") },
                visualTransformation = if (showToken) VisualTransformation.None
                    else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                        Icon(if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )

            // Refresh token
            OutlinedTextField(
                value = refreshTokenDraft,
                onValueChange = { refreshTokenDraft = it },
                label = { Text("Refresh Token (optional)") },
                visualTransformation = if (showRefresh) VisualTransformation.None
                    else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showRefresh = !showRefresh }) {
                        Icon(if (showRefresh) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            vm.settingsStore.setAccessToken(accessTokenDraft)
                            vm.settingsStore.setRefreshToken(refreshTokenDraft)
                            vm.tokenDidChange()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = accessTokenDraft.isNotEmpty()
                ) { Text("Apply & Reload") }

                if (settings.refreshToken.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { vm.refreshToken() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Refresh Token") }
                }
            }

            // Region
            ExposedDropdownMenuBox(expanded = regionExpanded, onExpandedChange = { regionExpanded = it }) {
                OutlinedTextField(
                    value = settings.region.label,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("API Region") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(regionExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = regionExpanded, onDismissRequest = { regionExpanded = false }) {
                    TeslaRegion.entries.forEach { r ->
                        DropdownMenuItem(
                            text = { Text(r.label) },
                            onClick = {
                                scope.launch { vm.settingsStore.setRegion(r) }
                                regionExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // ── Polling ───────────────────────────────────────────────────────────
        SettingsSection("Polling") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Poll interval", Modifier.weight(1f))
                Text("${settings.pollInterval.toInt()} s",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(
                value = settings.pollInterval.toFloat(),
                onValueChange = { scope.launch { vm.settingsStore.setPollInterval(it.toDouble()) } },
                onValueChangeFinished = { vm.restartPolling() },
                valueRange = 10f..120f,
                steps = 21
            )
            Text(
                "Lower values stay fresher but may keep the vehicle awake, draining the 12V battery.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ── Alerts ────────────────────────────────────────────────────────────
        SettingsSection("Alerts") {
            SwitchRow("Charge complete",
                settings.alertChargeDone) {
                scope.launch { vm.settingsStore.setAlertChargeDone(it) }
            }
            SwitchRow("Low battery", settings.alertLowBattery) {
                scope.launch { vm.settingsStore.setAlertLowBattery(it) }
            }
            if (settings.alertLowBattery) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Threshold  ${settings.lowBatteryPct}%", Modifier.weight(1f))
                }
                Slider(
                    value = settings.lowBatteryPct.toFloat(),
                    onValueChange = { scope.launch { vm.settingsStore.setLowBatteryPct(it.toInt()) } },
                    valueRange = 10f..50f,
                    steps = 7
                )
            }
            SwitchRow("Left unlocked", settings.alertUnlocked) {
                scope.launch { vm.settingsStore.setAlertUnlocked(it) }
            }
        }

        // ── Links ─────────────────────────────────────────────────────────────
        SettingsSection("Resources") {
            TextButton(onClick = { uriHandler.openUri("https://developer.tesla.com/docs/fleet-api") },
                modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Tesla Fleet API Docs")
            }
            TextButton(onClick = { uriHandler.openUri("https://tesla-info.com/tesla-token.php") },
                modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("How to get a token")
            }
        }

        // ── About ─────────────────────────────────────────────────────────────
        SettingsSection("About") {
            InfoRow("App",     "Rokid Tesla HUD")
            InfoRow("Version", "1.0")
            InfoRow("TCP Port","8092")
        }
    }
}

// ── Helpers ────────────────────────────────────────────────────────────────────

@Composable
fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
