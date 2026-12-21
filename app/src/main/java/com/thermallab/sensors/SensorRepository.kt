package com.thermallab.sensors

import android.content.Context
import android.os.PowerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

/**
 * Owns one sensor session. Create/close on the main thread, and sample sequentially.
 * The dashboard owns it during preview. A future logger can own its own session.
 */
class SensorRepository(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val battery = AndroidBatterySource(appContext)
    private val cpu = CpuSource()
    private val sysfs = PowerSupplySource()
    private val power = appContext.getSystemService(PowerManager::class.java)

    suspend fun sample(mode: DiscoveryMode, selectedFallback: String?): SensorSnapshot =
        runInterruptible(Dispatchers.IO) {
            val broadcast = battery.broadcastReadings(observationTime())
            val (candidates, discoveryStatus) = sysfs.sample(mode, broadcast.temperature)
            val selected = candidates.firstOrNull { it.id == selectedFallback && it.eligible }
            val canUseFallback = broadcast.temperature.validity in setOf(Validity.STALE, Validity.UNAVAILABLE)
            val current = battery.current()
            val utilization = cpu.utilization()
            val frequency = cpu.peakFrequency()
            val status = try {
                power?.currentThermalStatus
            } catch (_: RuntimeException) {
                null
            }
            SensorSnapshot(
                sampledAt = observationTime(),
                batteryTemperature = if (canUseFallback && selected != null) selected.reading else broadcast.temperature,
                androidTemperature = broadcast.temperature,
                batteryVoltage = broadcast.voltage,
                batteryCurrent = current,
                batteryLevel = broadcast.level,
                cpuUtilization = utilization,
                cpuFrequency = frequency,
                thermalStatus = status,
                temperatureCandidates = candidates,
                discoveryStatus = discoveryStatus
            )
        }

    override fun close() = battery.close()
}
