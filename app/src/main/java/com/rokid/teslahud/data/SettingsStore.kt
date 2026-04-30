package com.rokid.teslahud.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tesla_settings")

class SettingsStore(private val context: Context) {

    companion object {
        val KEY_ACCESS_TOKEN       = stringPreferencesKey("access_token")
        val KEY_REFRESH_TOKEN      = stringPreferencesKey("refresh_token")
        val KEY_VEHICLE_ID         = longPreferencesKey("selected_vehicle_id")
        val KEY_POLL_INTERVAL      = floatPreferencesKey("poll_interval")
        val KEY_GLASSES_FORMAT     = stringPreferencesKey("glasses_format")
        val KEY_REGION             = stringPreferencesKey("region")
        val KEY_ALERT_LOW_BATTERY  = booleanPreferencesKey("alert_low_battery")
        val KEY_LOW_BATTERY_PCT    = intPreferencesKey("low_battery_pct")
        val KEY_ALERT_CHARGE_DONE  = booleanPreferencesKey("alert_charge_complete")
        val KEY_ALERT_UNLOCKED     = booleanPreferencesKey("alert_unlocked")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { prefs ->
        Settings(
            accessToken      = prefs[KEY_ACCESS_TOKEN]      ?: "",
            refreshToken     = prefs[KEY_REFRESH_TOKEN]     ?: "",
            selectedVehicleId = prefs[KEY_VEHICLE_ID],
            pollInterval     = prefs[KEY_POLL_INTERVAL]?.toDouble() ?: 30.0,
            glassesFormat    = prefs[KEY_GLASSES_FORMAT]?.let {
                runCatching { GlassesFormat.valueOf(it) }.getOrNull()
            } ?: GlassesFormat.COMPACT,
            region           = prefs[KEY_REGION]?.let {
                runCatching { TeslaRegion.valueOf(it) }.getOrNull()
            } ?: TeslaRegion.NORTH_AMERICA,
            alertLowBattery  = prefs[KEY_ALERT_LOW_BATTERY]  ?: true,
            lowBatteryPct    = prefs[KEY_LOW_BATTERY_PCT]     ?: 20,
            alertChargeDone  = prefs[KEY_ALERT_CHARGE_DONE]   ?: true,
            alertUnlocked    = prefs[KEY_ALERT_UNLOCKED]      ?: false
        )
    }

    suspend fun update(block: suspend MutablePreferences.() -> Unit) {
        context.dataStore.edit(block)
    }

    suspend fun setAccessToken(v: String)      = update { this[KEY_ACCESS_TOKEN]      = v }
    suspend fun setRefreshToken(v: String)     = update { this[KEY_REFRESH_TOKEN]     = v }
    suspend fun setVehicleId(v: Long?)         = update { if (v != null) this[KEY_VEHICLE_ID] = v else remove(KEY_VEHICLE_ID) }
    suspend fun setPollInterval(v: Double)     = update { this[KEY_POLL_INTERVAL]     = v.toFloat() }
    suspend fun setGlassesFormat(v: GlassesFormat) = update { this[KEY_GLASSES_FORMAT] = v.name }
    suspend fun setRegion(v: TeslaRegion)      = update { this[KEY_REGION]            = v.name }
    suspend fun setAlertLowBattery(v: Boolean) = update { this[KEY_ALERT_LOW_BATTERY] = v }
    suspend fun setLowBatteryPct(v: Int)       = update { this[KEY_LOW_BATTERY_PCT]   = v }
    suspend fun setAlertChargeDone(v: Boolean) = update { this[KEY_ALERT_CHARGE_DONE] = v }
    suspend fun setAlertUnlocked(v: Boolean)   = update { this[KEY_ALERT_UNLOCKED]    = v }
}

data class Settings(
    val accessToken:       String       = "",
    val refreshToken:      String       = "",
    val selectedVehicleId: Long?        = null,
    val pollInterval:      Double       = 30.0,
    val glassesFormat:     GlassesFormat = GlassesFormat.COMPACT,
    val region:            TeslaRegion  = TeslaRegion.NORTH_AMERICA,
    val alertLowBattery:   Boolean      = true,
    val lowBatteryPct:     Int          = 20,
    val alertChargeDone:   Boolean      = true,
    val alertUnlocked:     Boolean      = false
) {
    val hasToken: Boolean get() = accessToken.isNotEmpty()
}
