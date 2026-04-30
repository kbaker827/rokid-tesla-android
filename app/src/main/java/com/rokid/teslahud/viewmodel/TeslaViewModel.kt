package com.rokid.teslahud.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rokid.teslahud.data.*
import com.rokid.teslahud.glasses.GlassesServer
import com.rokid.teslahud.service.TeslaApiClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class TeslaViewModel(app: Application) : AndroidViewModel(app) {

    // ── Dependencies ─────────────────────────────────────────────────────────

    val settingsStore = SettingsStore(app)
    private val api   = TeslaApiClient()
    val glasses       = GlassesServer()

    // ── State ────────────────────────────────────────────────────────────────

    private val _appState       = MutableStateFlow<AppState>(AppState.Idle)
    val appState: StateFlow<AppState> = _appState

    private val _vehicles       = MutableStateFlow<List<TeslaVehicle>>(emptyList())
    val vehicles: StateFlow<List<TeslaVehicle>> = _vehicles

    private val _selectedVehicle = MutableStateFlow<TeslaVehicle?>(null)
    val selectedVehicle: StateFlow<TeslaVehicle?> = _selectedVehicle

    private val _vehicleData    = MutableStateFlow<TeslaVehicleData?>(null)
    val vehicleData: StateFlow<TeslaVehicleData?> = _vehicleData

    private val _lastUpdated    = MutableStateFlow<Long?>(null)
    val lastUpdated: StateFlow<Long?> = _lastUpdated

    private val _recentAlerts   = MutableStateFlow<List<String>>(emptyList())
    val recentAlerts: StateFlow<List<String>> = _recentAlerts

    private val _commandInFlight = MutableStateFlow(false)
    val commandInFlight: StateFlow<Boolean> = _commandInFlight

    val settings: StateFlow<Settings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val glassesClientCount: StateFlow<Int> = glasses.clientCount

    // ── Alert tracking ───────────────────────────────────────────────────────

    private var prevCharging          = ""
    private var prevLocked            = true
    private var didAlertLowBattery    = false

    // ── Polling ──────────────────────────────────────────────────────────────

    private var pollJob: Job? = null

    // ── Init ─────────────────────────────────────────────────────────────────

    init {
        glasses.start()
        viewModelScope.launch {
            settings.collect { s ->
                if (s.hasToken && _appState.value == AppState.Idle && _vehicles.value.isEmpty()) {
                    loadVehicles()
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        glasses.stop()
    }

    // ── Public actions ───────────────────────────────────────────────────────

    fun tokenDidChange() {
        viewModelScope.launch {
            val s = settings.value
            if (s.hasToken) {
                _appState.value = AppState.Idle
                loadVehicles()
            } else {
                _appState.value = AppState.NoToken
                stopPolling()
            }
        }
    }

    suspend fun loadVehicles() {
        val s = settings.value
        _appState.value = AppState.LoadingVehicles
        try {
            val list = api.listVehicles(s.accessToken, s.region)
            _vehicles.value = list
            val saved = s.selectedVehicleId?.let { id -> list.firstOrNull { it.id == id } }
            val pick  = saved ?: list.firstOrNull()
            _selectedVehicle.value = pick
            if (pick != null) settingsStore.setVehicleId(pick.id)
            _appState.value = AppState.Idle
            if (pick != null) refreshData()
        } catch (e: Exception) {
            _appState.value = AppState.Error(e.message ?: "Unknown error")
        }
    }

    fun selectVehicle(v: TeslaVehicle) {
        _selectedVehicle.value = v
        _vehicleData.value = null
        viewModelScope.launch {
            settingsStore.setVehicleId(v.id)
            stopPolling()
            refreshData()
        }
    }

    fun wakeVehicle() {
        val v = _selectedVehicle.value ?: return
        val s = settings.value
        viewModelScope.launch {
            _appState.value = AppState.Waking
            glasses.broadcastStatus("Waking ${v.displayName}…")
            try {
                val awake = api.wakeAndWait(v.id, s.accessToken, s.region)
                _selectedVehicle.value = awake
                _appState.value = AppState.Idle
                refreshData()
            } catch (e: Exception) {
                _appState.value = AppState.Error(e.message ?: "Wake failed")
            }
        }
    }

    fun refreshDataManual() {
        viewModelScope.launch { refreshData() }
    }

    private suspend fun refreshData() {
        val v = _selectedVehicle.value ?: return
        val s = settings.value
        if (!v.isOnline) {
            _appState.value = AppState.Error("Vehicle is ${v.stateLabel}. Wake it first.")
            return
        }
        _appState.value = AppState.Polling
        try {
            val data = api.vehicleData(v.id, s.accessToken, s.region)
            _vehicleData.value = data
            _lastUpdated.value = System.currentTimeMillis()
            _appState.value = AppState.Idle
            glasses.broadcastVehicle(data, v, s.glassesFormat)
            checkAlerts(data, s)
            startPollingIfNeeded(s)
        } catch (e: TeslaError.VehicleAsleep) {
            _appState.value = AppState.Error("Vehicle fell asleep.")
            stopPolling()
        } catch (e: TeslaError.Unauthorized) {
            _appState.value = AppState.Error("Token expired. Please update your access token.")
            stopPolling()
        } catch (e: Exception) {
            _appState.value = AppState.Error(e.message ?: "Fetch failed")
        }
    }

    // ── Polling ──────────────────────────────────────────────────────────────

    private fun startPollingIfNeeded(s: Settings) {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay((s.pollInterval * 1000).toLong())
                refreshData()
            }
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    fun restartPolling() {
        stopPolling()
        if (_selectedVehicle.value?.isOnline == true) {
            viewModelScope.launch { refreshData() }
        }
    }

    // ── Commands ─────────────────────────────────────────────────────────────

    fun toggleLock() = runCommand {
        val v = _selectedVehicle.value ?: return@runCommand
        val s = settings.value
        val data = _vehicleData.value ?: return@runCommand
        if (data.vehicleState.locked) {
            api.unlockDoors(v.id, s.accessToken, s.region)
            postAlert("🔓 ${v.displayName} unlocked")
        } else {
            api.lockDoors(v.id, s.accessToken, s.region)
            postAlert("🔒 ${v.displayName} locked")
        }
        refreshData()
    }

    fun toggleClimate() = runCommand {
        val v = _selectedVehicle.value ?: return@runCommand
        val s = settings.value
        val data = _vehicleData.value ?: return@runCommand
        if (data.climateState.isClimateOn) {
            api.stopClimate(v.id, s.accessToken, s.region)
            postAlert("❄️ Climate off")
        } else {
            api.startClimate(v.id, s.accessToken, s.region)
            postAlert("🌡 Climate on")
        }
        refreshData()
    }

    fun honkHorn() = runCommand {
        val v = _selectedVehicle.value ?: return@runCommand
        val s = settings.value
        api.honkHorn(v.id, s.accessToken, s.region)
    }

    fun flashLights() = runCommand {
        val v = _selectedVehicle.value ?: return@runCommand
        val s = settings.value
        api.flashLights(v.id, s.accessToken, s.region)
    }

    fun openChargePort() = runCommand {
        val v = _selectedVehicle.value ?: return@runCommand
        val s = settings.value
        api.openChargePort(v.id, s.accessToken, s.region)
        postAlert("🔌 Charge port opened")
        refreshData()
    }

    fun refreshToken() {
        viewModelScope.launch {
            val s = settings.value
            if (s.refreshToken.isEmpty()) return@launch
            try {
                val tokens = api.refreshAccessToken(s.refreshToken)
                settingsStore.setAccessToken(tokens.accessToken)
                settingsStore.setRefreshToken(tokens.refreshToken)
                tokenDidChange()
            } catch (e: Exception) {
                _appState.value = AppState.Error("Token refresh failed: ${e.message}")
            }
        }
    }

    // ── Alerts ───────────────────────────────────────────────────────────────

    private fun checkAlerts(data: TeslaVehicleData, s: Settings) {
        val c  = data.chargeState
        val vs = data.vehicleState

        if (s.alertChargeDone && prevCharging == "Charging" && c.chargingState == "Complete") {
            postAlert("✅ ${_selectedVehicle.value?.displayName ?: "Tesla"} fully charged!")
        }
        if (s.alertLowBattery && c.batteryLevel <= s.lowBatteryPct
            && c.chargingState == "Disconnected" && !didAlertLowBattery) {
            postAlert("🪫 Low battery: ${c.batteryLevel}%  ${c.rangeFormatted}")
            didAlertLowBattery = true
        }
        if (c.batteryLevel > s.lowBatteryPct) didAlertLowBattery = false

        if (s.alertUnlocked && prevLocked && !vs.locked && data.driveState.shiftState == null) {
            postAlert("🔓 ${_selectedVehicle.value?.displayName ?: "Tesla"} left unlocked")
        }
        prevCharging = c.chargingState
        prevLocked   = vs.locked
    }

    private fun postAlert(text: String) {
        _recentAlerts.value = (_recentAlerts.value.toMutableList().also { it.add(0, text) })
            .take(20)
        glasses.broadcastAlert(text)
    }

    // ── Helper ───────────────────────────────────────────────────────────────

    private fun runCommand(block: suspend () -> Unit): Job = viewModelScope.launch {
        _commandInFlight.value = true
        try {
            block()
        } catch (e: Exception) {
            _appState.value = AppState.Error(e.message ?: "Command failed")
        } finally {
            _commandInFlight.value = false
        }
    }
}
