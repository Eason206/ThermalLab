package com.thermallab.sensors

import androidx.annotation.StringRes
import com.thermallab.R

data class SensorText(@param:StringRes val resource: Int, val arguments: List<Any> = emptyList())
data class ObservationTime(val wallTimeMillis: Long, val elapsedRealtimeNanos: Long)

enum class Validity {
    AVAILABLE,
    UNVERIFIED,
    STALE,
    UNAVAILABLE
}

data class Reading(
    val value: Double?,
    val raw: String?,
    val source: String,
    val validity: Validity,
    val observedAt: ObservationTime?,
    val lastChangedAt: ObservationTime? = null,
    val detail: SensorText? = null
) {
    companion object {
        fun unavailable(source: String, detail: SensorText, time: ObservationTime? = null, raw: String? = null) =
            Reading(null, raw, source, Validity.UNAVAILABLE, time, detail = detail)
    }
}

data class TemperatureCandidate(
    val id: String,
    val reading: Reading,
    val eligible: Boolean,
    val comparison: SensorText
)

data class SensorSnapshot(
    val sampledAt: ObservationTime,
    val batteryTemperature: Reading,
    val androidTemperature: Reading,
    val batteryVoltage: Reading,
    val batteryCurrent: Reading,
    val batteryLevel: Reading,
    val cpuUtilization: Reading,
    val cpuFrequency: Reading,
    val thermalStatus: Int?,
    val temperatureCandidates: List<TemperatureCandidate>,
    val discoveryStatus: SensorText?
)

internal fun batteryCelsius(raw: Long): Double? =
    (raw / 10.0).takeIf { it in -40.0..100.0 }

/** Observation times are local to this process. A repeated number cannot establish freshness. */
internal class TemperatureHistory(private val staleAfterNanos: Long = 120_000_000_000L) {
    private var currentRaw: Long? = null
    private var firstObservedAt: ObservationTime? = null
    private var lastChangedAt: ObservationTime? = null

    fun observe(raw: Long?, at: ObservationTime) {
        if (raw == null) {
            currentRaw = null
            firstObservedAt = null
            lastChangedAt = null
            return
        }
        if (currentRaw == null) {
            firstObservedAt = at
        } else if (raw != currentRaw) {
            lastChangedAt = at
        }
        currentRaw = raw
    }

    fun reading(raw: String?, source: String, observedAt: ObservationTime, now: ObservationTime): Reading {
        val start = lastChangedAt ?: firstObservedAt
        val value = currentRaw?.let(::batteryCelsius)
        if (value == null || start == null) {
            return Reading.unavailable(source, SensorText(R.string.temperature_invalid), observedAt, raw)
        }
        val stale = now.elapsedRealtimeNanos - start.elapsedRealtimeNanos >= staleAfterNanos
        val validity = when {
            stale -> Validity.STALE
            lastChangedAt == null -> Validity.UNVERIFIED
            else -> Validity.AVAILABLE
        }
        val detail = when (validity) {
            Validity.STALE -> SensorText(R.string.temperature_stale)
            Validity.UNVERIFIED -> SensorText(R.string.temperature_waiting)
            else -> null
        }
        return Reading(value, raw, source, validity, observedAt, lastChangedAt, detail)
    }
}
