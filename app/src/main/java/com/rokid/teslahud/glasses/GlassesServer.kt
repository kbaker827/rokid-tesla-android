package com.rokid.teslahud.glasses

import com.google.gson.Gson
import com.rokid.teslahud.data.GlassesFormat
import com.rokid.teslahud.data.TeslaVehicle
import com.rokid.teslahud.data.TeslaVehicleData
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket

class GlassesServer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson  = Gson()

    private val _clientCount = MutableStateFlow(0)
    val clientCount: StateFlow<Int> = _clientCount

    private val clients = mutableListOf<PrintWriter>()
    private val lock    = Any()

    private var serverJob: Job? = null

    // ── Lifecycle ────────────────────────────────────────────────────────────

    fun start() {
        if (serverJob?.isActive == true) return
        serverJob = scope.launch {
            runServer()
        }
    }

    fun stop() {
        serverJob?.cancel()
        serverJob = null
        synchronized(lock) {
            clients.forEach { runCatching { it.close() } }
            clients.clear()
        }
        _clientCount.value = 0
    }

    private suspend fun runServer() {
        while (isActive) {
            try {
                val server = ServerSocket(8092)
                println("[GlassesServer] Listening on :8092")
                try {
                    while (isActive) {
                        val socket = server.accept()
                        launch { handleClient(socket) }
                    }
                } finally {
                    server.close()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("[GlassesServer] Error: ${e.message} — restarting in 3s")
                delay(3_000)
            }
        }
    }

    private suspend fun handleClient(socket: Socket) {
        val writer = PrintWriter(socket.getOutputStream(), true)
        addClient(writer)
        try {
            // Block reading (client→server traffic not expected; detect close)
            socket.getInputStream().use { it.read() }
        } catch (_: Exception) {
        } finally {
            removeClient(writer)
            runCatching { socket.close() }
        }
    }

    private fun addClient(w: PrintWriter) {
        synchronized(lock) { clients.add(w) }
        _clientCount.value = clients.size
    }

    private fun removeClient(w: PrintWriter) {
        synchronized(lock) { clients.remove(w) }
        _clientCount.value = clients.size
    }

    // ── Broadcast ────────────────────────────────────────────────────────────

    private fun broadcast(obj: Any) {
        val line = gson.toJson(obj) + "\n"
        val dead = mutableListOf<PrintWriter>()
        synchronized(lock) {
            clients.forEach { w ->
                try { w.print(line); w.flush() }
                catch (_: Exception) { dead.add(w) }
            }
            clients.removeAll(dead)
        }
        _clientCount.value = clients.size
    }

    // ── Public API ────────────────────────────────────────────────────────────

    fun broadcastVehicle(data: TeslaVehicleData, vehicle: TeslaVehicle, format: GlassesFormat) {
        val text = formatText(data, vehicle, format)
        broadcast(mapOf("type" to "vehicle", "vehicle" to vehicle.displayName, "text" to text))
    }

    fun broadcastAlert(text: String) {
        broadcast(mapOf("type" to "alert", "text" to text))
    }

    fun broadcastStatus(text: String) {
        broadcast(mapOf("type" to "status", "text" to text))
    }

    // ── Format helpers ────────────────────────────────────────────────────────

    private fun formatText(data: TeslaVehicleData, vehicle: TeslaVehicle, format: GlassesFormat): String {
        val c  = data.chargeState
        val cl = data.climateState
        val d  = data.driveState
        val vs = data.vehicleState

        return when (format) {
            GlassesFormat.COMPACT -> buildList {
                add("${c.batteryLevel}%  ${c.rangeFormatted}")
                if (c.chargingState == "Charging") add("⚡ ${c.chargeRateFormatted}")
                else add(c.chargingState)
                if (d.isDriving) add(d.speedFormatted)
                else cl.insideTempF?.let { if (cl.isClimateOn) add("🌡 $it") }
            }.joinToString("  |  ")

            GlassesFormat.DETAILED -> buildList {
                add(vehicle.displayName)
                add("🔋 ${c.batteryLevel}%  ${c.rangeFormatted}  ${c.chargingState}")
                if (c.chargingState == "Charging") add("⚡ ${c.chargeRateFormatted}  ${c.etaFormatted}")
                if (d.isDriving) add("🚗 ${d.speedFormatted}  Gear: ${d.gearLabel}")
                val inside  = cl.insideTempF
                val outside = cl.outsideTempF
                if (inside != null && outside != null) {
                    val hvac = if (cl.isClimateOn) "🌡 On" else "🌡 Off"
                    add("$hvac  In:$inside  Out:$outside")
                }
                add("${if (vs.locked) "🔒 Locked" else "🔓 Unlocked"}  ${vs.odometerFormatted}")
            }.joinToString("\n")

            GlassesFormat.MINIMAL -> {
                val chg = if (c.chargingState == "Charging") " ⚡" else ""
                "${c.batteryLevel}%  ${c.rangeFormatted}$chg"
            }
        }
    }
}
