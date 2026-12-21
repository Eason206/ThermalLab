package com.thermallab.sensors

import com.thermallab.R
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import androidx.core.content.ContextCompat

internal fun observationTime() =
    ObservationTime(System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos())

internal class AndroidBatterySource(private val context: Context) : AutoCloseable {
    private val manager = context.getSystemService(BatteryManager::class.java)
    private val temperatureHistory = TemperatureHistory()
    private var update: BatteryUpdate? = null

    private data class BatteryUpdate(val intent: Intent, val at: ObservationTime)

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_BATTERY_CHANGED) return
            accept(intent)
        }
    }

    init {
        // Registration schedules delivery of the initial sticky event as well as subsequent updates.
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    @Synchronized
    private fun accept(intent: Intent) {
        val at = observationTime()
        val raw = intent.batteryInt(BatteryManager.EXTRA_TEMPERATURE)?.toLong()
        temperatureHistory.observe(raw?.takeIf { batteryCelsius(it) != null }, at)
        update = BatteryUpdate(intent, at)
    }

    @Synchronized
    fun broadcastReadings(now: ObservationTime): BroadcastReadings {
        val temperatureSource = "ACTION_BATTERY_CHANGED · temperature"
        val voltageSource = "ACTION_BATTERY_CHANGED · voltage"
        val levelSource = "ACTION_BATTERY_CHANGED · level / scale"
        val latest = update ?: return BroadcastReadings(
            Reading.unavailable(temperatureSource, SensorText(R.string.battery_broadcast_waiting)),
            Reading.unavailable(voltageSource, SensorText(R.string.battery_broadcast_waiting)),
            Reading.unavailable(levelSource, SensorText(R.string.battery_broadcast_waiting))
        )

        val temperatureRaw = latest.intent.batteryInt(BatteryManager.EXTRA_TEMPERATURE)
        val voltageRaw = latest.intent.batteryInt(BatteryManager.EXTRA_VOLTAGE)
        val level = latest.intent.batteryInt(BatteryManager.EXTRA_LEVEL)
        val scale = latest.intent.batteryInt(BatteryManager.EXTRA_SCALE)
        val rawLevel = level?.let { "$it/${scale ?: "missing"}" }
        return BroadcastReadings(
            temperatureHistory.reading(temperatureRaw?.toString(), temperatureSource, latest.at, now),
            if (voltageRaw != null && voltageRaw > 0) {
                Reading(voltageRaw / 1_000.0, voltageRaw.toString(), voltageSource, Validity.AVAILABLE, latest.at)
            } else {
                Reading.unavailable(voltageSource, SensorText(R.string.voltage_invalid), latest.at, voltageRaw?.toString())
            },
            if (scale != null && scale > 0 && level != null && level in 0..scale) {
                Reading(level * 100.0 / scale, rawLevel, levelSource, Validity.AVAILABLE, latest.at)
            } else {
                Reading.unavailable(levelSource, SensorText(R.string.level_invalid), latest.at, rawLevel)
            }
        )
    }

    fun current(): Reading {
        val source = "BatteryManager · CURRENT_NOW"
        val raw = try {
            manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        } catch (_: RuntimeException) {
            null
        }
        val at = observationTime()
        return if (raw == null || raw == Int.MIN_VALUE) {
            Reading.unavailable(source, SensorText(R.string.current_unavailable), at)
        } else {
            Reading(raw / 1_000.0, raw.toString(), source, Validity.AVAILABLE, at)
        }
    }

    override fun close() = context.unregisterReceiver(receiver)

    private fun Intent.batteryInt(key: String): Int? =
        if (getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) && hasExtra(key)) {
            getIntExtra(key, Int.MIN_VALUE).takeUnless { it == Int.MIN_VALUE }
        } else {
            null
        }
}

internal data class BroadcastReadings(val temperature: Reading, val voltage: Reading, val level: Reading)
