package com.rokid.teslahud.data

import com.google.gson.annotations.SerializedName

// ── Vehicle list ─────────────────────────────────────────────────────────────

data class TeslaVehicle(
    @SerializedName("id")           val id: Long,
    @SerializedName("vehicle_id")   val vehicleId: Long,
    @SerializedName("vin")          val vin: String,
    @SerializedName("display_name") val displayName: String,
    @SerializedName("state")        val state: String   // online | asleep | offline
) {
    val isOnline: Boolean get() = state == "online"

    val stateLabel: String get() = when (state) {
        "online"  -> "Online"
        "asleep"  -> "Asleep"
        "offline" -> "Offline"
        else      -> state.replaceFirstChar { it.uppercase() }
    }
}

data class TeslaVehicleListResponse(
    @SerializedName("response") val response: List<TeslaVehicle>,
    @SerializedName("count")    val count: Int
)

data class TeslaVehicleResponse(
    @SerializedName("response") val response: TeslaVehicle
)

// ── Vehicle data ──────────────────────────────────────────────────────────────

data class TeslaVehicleData(
    @SerializedName("charge_state")   val chargeState:   ChargeState,
    @SerializedName("climate_state")  val climateState:  ClimateState,
    @SerializedName("drive_state")    val driveState:    DriveState,
    @SerializedName("vehicle_state")  val vehicleState:  VehicleState
)

data class TeslaVehicleDataResponse(
    @SerializedName("response") val response: TeslaVehicleData
)

// ── Charge state ──────────────────────────────────────────────────────────────

data class ChargeState(
    @SerializedName("battery_level")          val batteryLevel:        Int,
    @SerializedName("battery_range")          val batteryRange:        Double,
    @SerializedName("charging_state")         val chargingState:       String,   // Disconnected|Charging|Complete|Stopped
    @SerializedName("charge_rate")            val chargeRate:          Double,   // mph
    @SerializedName("minutes_to_full_charge") val minutesToFullCharge: Int,
    @SerializedName("charge_energy_added")    val chargeEnergyAdded:   Double,   // kWh
    @SerializedName("charger_power")          val chargerPower:        Int,      // kW
    @SerializedName("charge_port_door_open")  val chargePortOpen:      Boolean
) {
    val rangeFormatted: String get() = "%.0f mi".format(batteryRange)

    val chargeRateFormatted: String
        get() = if (chargingState == "Charging")
            "%.0f mi/hr  %d kW".format(chargeRate, chargerPower) else ""

    val etaFormatted: String
        get() {
            if (chargingState != "Charging" || minutesToFullCharge <= 0) return ""
            val h = minutesToFullCharge / 60
            val m = minutesToFullCharge % 60
            return if (h > 0) "${h}h ${m}m to full" else "${m}m to full"
        }

    val batteryIcon: String
        get() = when {
            batteryLevel < 20 -> "battery_0_bar"
            batteryLevel < 50 -> "battery_2_bar"
            batteryLevel < 80 -> "battery_4_bar"
            else              -> "battery_full"
        }
}

// ── Climate state ─────────────────────────────────────────────────────────────

data class ClimateState(
    @SerializedName("inside_temp")         val insideTemp:        Double?,
    @SerializedName("outside_temp")        val outsideTemp:       Double?,
    @SerializedName("is_climate_on")       val isClimateOn:       Boolean,
    @SerializedName("driver_temp_setting") val driverTempSetting: Double
) {
    val insideTempF:  String? get() = insideTemp?.let { "%.0f°F".format(it * 9 / 5 + 32) }
    val outsideTempF: String? get() = outsideTemp?.let { "%.0f°F".format(it * 9 / 5 + 32) }
}

// ── Drive state ───────────────────────────────────────────────────────────────

data class DriveState(
    @SerializedName("speed")       val speed:      Int?,
    @SerializedName("power")       val power:      Int?,
    @SerializedName("shift_state") val shiftState: String?,
    @SerializedName("latitude")    val latitude:   Double?,
    @SerializedName("longitude")   val longitude:  Double?
) {
    val isDriving: Boolean get() = shiftState == "D" || shiftState == "R" || shiftState == "N"
    val speedFormatted: String get() = speed?.let { "$it mph" } ?: "Parked"
    val gearLabel: String get() = shiftState ?: "P"
}

// ── Vehicle state ─────────────────────────────────────────────────────────────

data class VehicleState(
    @SerializedName("odometer")    val odometer:   Double,
    @SerializedName("locked")      val locked:     Boolean,
    @SerializedName("ft")          val frontTrunk: Int,
    @SerializedName("rt")          val rearTrunk:  Int,
    @SerializedName("sentry_mode") val sentryMode: Boolean
) {
    val odometerFormatted: String get() = "%.0f mi".format(odometer)
}

// ── Display format ────────────────────────────────────────────────────────────

enum class GlassesFormat(val label: String) {
    COMPACT("Compact"),
    DETAILED("Detailed"),
    MINIMAL("Minimal")
}

// ── Region ────────────────────────────────────────────────────────────────────

enum class TeslaRegion(val label: String, val baseUrl: String) {
    NORTH_AMERICA("North America",       "https://fleet-api.prd.na.vn.cloud.tesla.com"),
    EUROPE(       "Europe / EMEA",       "https://fleet-api.prd.eu.vn.cloud.tesla.com"),
    CHINA(        "China",               "https://fleet-api.prd.cn.vn.cloud.tesla.com")
}

// ── Token response ────────────────────────────────────────────────────────────

data class TokenResponse(
    @SerializedName("access_token")  val accessToken:  String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("expires_in")    val expiresIn:    Int
)

// ── Errors ────────────────────────────────────────────────────────────────────

sealed class TeslaError(message: String) : Exception(message) {
    class Unauthorized   : TeslaError("Invalid or expired access token.")
    class VehicleAsleep  : TeslaError("Vehicle is asleep. Try waking it first.")
    class WakeTimeout    : TeslaError("Vehicle did not come online in time.")
    class RateLimited    : TeslaError("Rate limited by Tesla API. Try again later.")
    class ApiError(code: Int, body: String) : TeslaError("API error $code: $body")
    class NoVehicle      : TeslaError("No vehicle selected.")
}

// ── App state ─────────────────────────────────────────────────────────────────

sealed class AppState {
    object NoToken         : AppState()
    object Idle            : AppState()
    object LoadingVehicles : AppState()
    object Waking          : AppState()
    object Polling         : AppState()
    data class Error(val message: String) : AppState()
}
