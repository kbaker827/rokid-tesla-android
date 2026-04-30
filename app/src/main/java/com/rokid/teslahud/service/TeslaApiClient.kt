package com.rokid.teslahud.service

import com.google.gson.Gson
import com.rokid.teslahud.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class TeslaApiClient {

    private val gson = Gson()
    private val json = "application/json".toMediaType()

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    // ── Vehicles ────────────────────────────────────────────────────────────

    suspend fun listVehicles(token: String, region: TeslaRegion): List<TeslaVehicle> =
        withContext(Dispatchers.IO) {
            val resp = get<TeslaVehicleListResponse>("${region.baseUrl}/api/1/vehicles", token)
            resp.response
        }

    suspend fun wakeUp(vehicleId: Long, token: String, region: TeslaRegion): TeslaVehicle =
        withContext(Dispatchers.IO) {
            val resp = post<TeslaVehicleResponse>(
                "${region.baseUrl}/api/1/vehicles/$vehicleId/wake_up", token, null
            )
            resp.response
        }

    suspend fun wakeAndWait(
        vehicleId: Long, token: String, region: TeslaRegion,
        maxAttempts: Int = 10
    ): TeslaVehicle = withContext(Dispatchers.IO) {
        wakeUp(vehicleId, token, region)
        repeat(maxAttempts) {
            delay(3_000)
            val vehicles = listVehicles(token, region)
            val v = vehicles.firstOrNull { it.id == vehicleId }
            if (v?.isOnline == true) return@withContext v
        }
        throw TeslaError.WakeTimeout()
    }

    suspend fun vehicleData(
        vehicleId: Long, token: String, region: TeslaRegion
    ): TeslaVehicleData = withContext(Dispatchers.IO) {
        val endpoints = "charge_state,climate_state,drive_state,vehicle_state"
        val url = "${region.baseUrl}/api/1/vehicles/$vehicleId/vehicle_data?endpoints=$endpoints"
        val resp = get<TeslaVehicleDataResponse>(url, token)
        resp.response
    }

    // ── Commands ────────────────────────────────────────────────────────────

    suspend fun lockDoors(vehicleId: Long, token: String, region: TeslaRegion) =
        command("${region.baseUrl}/api/1/vehicles/$vehicleId/command/door_lock", token)

    suspend fun unlockDoors(vehicleId: Long, token: String, region: TeslaRegion) =
        command("${region.baseUrl}/api/1/vehicles/$vehicleId/command/door_unlock", token)

    suspend fun startClimate(vehicleId: Long, token: String, region: TeslaRegion) =
        command("${region.baseUrl}/api/1/vehicles/$vehicleId/command/auto_conditioning_start", token)

    suspend fun stopClimate(vehicleId: Long, token: String, region: TeslaRegion) =
        command("${region.baseUrl}/api/1/vehicles/$vehicleId/command/auto_conditioning_stop", token)

    suspend fun honkHorn(vehicleId: Long, token: String, region: TeslaRegion) =
        command("${region.baseUrl}/api/1/vehicles/$vehicleId/command/honk_horn", token)

    suspend fun flashLights(vehicleId: Long, token: String, region: TeslaRegion) =
        command("${region.baseUrl}/api/1/vehicles/$vehicleId/command/flash_lights", token)

    suspend fun openChargePort(vehicleId: Long, token: String, region: TeslaRegion) =
        command("${region.baseUrl}/api/1/vehicles/$vehicleId/command/charge_port_door_open", token)

    // ── Token refresh ────────────────────────────────────────────────────────

    suspend fun refreshAccessToken(refreshToken: String): TokenResponse = withContext(Dispatchers.IO) {
        val body = mapOf(
            "grant_type"    to "refresh_token",
            "client_id"     to "ownerapi",
            "refresh_token" to refreshToken,
            "scope"         to "openid email offline_access"
        )
        val req = Request.Builder()
            .url("https://auth.tesla.com/oauth2/v3/token")
            .post(gson.toJson(body).toRequestBody(json))
            .header("Content-Type", "application/json")
            .build()
        val resp = http.newCall(req).execute()
        val bodyStr = resp.body?.string() ?: ""
        checkResponse(resp.code, bodyStr)
        gson.fromJson(bodyStr, TokenResponse::class.java)
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private inline fun <reified T> get(url: String, token: String): T {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        val resp = http.newCall(req).execute()
        val body = resp.body?.string() ?: ""
        checkResponse(resp.code, body)
        return gson.fromJson(body, T::class.java)
    }

    private inline fun <reified T> post(url: String, token: String, bodyMap: Map<String, Any?>?): T {
        val reqBody = (bodyMap?.let { gson.toJson(it) } ?: "{}").toRequestBody(json)
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .post(reqBody)
            .build()
        val resp = http.newCall(req).execute()
        val body = resp.body?.string() ?: ""
        checkResponse(resp.code, body)
        return gson.fromJson(body, T::class.java)
    }

    private fun command(url: String, token: String) {
        val reqBody = "{}".toRequestBody(json)
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .post(reqBody)
            .build()
        val resp = http.newCall(req).execute()
        checkResponse(resp.code, resp.body?.string() ?: "")
    }

    private fun checkResponse(code: Int, body: String) {
        when (code) {
            in 200..299 -> return
            401         -> throw TeslaError.Unauthorized()
            408         -> throw TeslaError.VehicleAsleep()
            429         -> throw TeslaError.RateLimited()
            else        -> throw TeslaError.ApiError(code, body.take(200))
        }
    }
}
