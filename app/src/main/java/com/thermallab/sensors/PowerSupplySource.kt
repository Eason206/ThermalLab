package com.thermallab.sensors

import com.thermallab.R
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class DiscoveryMode { OFF, APP_ACCESS, ROOT }

internal class PowerSupplySource {
    private val directory = File("/sys/class/power_supply")
    private val supplyName = Regex("[a-zA-Z0-9_.-]{1,48}")
    private var mode = DiscoveryMode.OFF
    private var rootFailure: Scan? = null
    private val tracks = mutableMapOf<String, CandidateHistory>()

    private class CandidateHistory(
        val temperature: TemperatureHistory = TemperatureHistory(),
        var agreedWithAndroid: Boolean = false
    )

    fun sample(requestedMode: DiscoveryMode, android: Reading): Pair<List<TemperatureCandidate>, SensorText?> {
        if (mode != requestedMode) {
            tracks.clear()
            rootFailure = null
            mode = requestedMode
        }
        if (mode == DiscoveryMode.OFF) return emptyList<TemperatureCandidate>() to null

        val result = if (mode == DiscoveryMode.ROOT) {
            rootFailure ?: scanAsRoot().also { if (it.supplies.isEmpty()) rootFailure = it }
        } else {
            scanDirectly()
        }
        val at = observationTime()
        tracks.keys.retainAll(result.supplies.keys)
        val candidates = result.supplies.map { (name, raw) ->
            val id = File(directory, "$name/temp").path
            val source = if (mode == DiscoveryMode.ROOT) "$id · root" else id
            val track = tracks.getOrPut(name) { CandidateHistory() }
            val rawValue = raw?.toLongOrNull()?.takeIf { batteryCelsius(it) != null }
            track.temperature.observe(rawValue, at)
            val reading = track.temperature.reading(raw, source, at, at)
            val androidValue = android.value
            val candidateValue = reading.value
            val agreesNow = androidValue != null && candidateValue != null &&
                abs(androidValue - candidateValue) <= 2.0
            track.agreedWithAndroid = track.agreedWithAndroid || agreesNow
            val eligible = reading.validity == Validity.AVAILABLE &&
                (track.agreedWithAndroid || androidValue == null)
            val comparison = when {
                track.agreedWithAndroid -> SensorText(R.string.comparison_agrees)
                androidValue == null -> SensorText(R.string.comparison_no_android)
                candidateValue == null -> SensorText(R.string.comparison_unavailable)
                else -> SensorText(R.string.comparison_disagrees)
            }
            TemperatureCandidate(id, reading, eligible, comparison)
        }
        return candidates to result.message
    }

    private fun scanDirectly(): Scan {
        val nodes = listChildren(directory) ?: return Scan(emptyMap(), SensorText(R.string.sysfs_unreadable))
        val supplies = nodes.filter { supplyName.matches(it.name) && readFirstLine(File(it, "type")) == "Battery" }
            .sortedBy { it.name }
            .associate { it.name to readFirstLine(File(it, "temp")) }
        return Scan(supplies, if (supplies.isEmpty()) SensorText(R.string.sysfs_no_battery) else null)
    }

    private fun scanAsRoot(): Scan {
        // Fixed, read-only script. No file paths or shell fragments are accepted from the UI.
        val script = """
            count=0
            for node in /sys/class/power_supply/*; do
                IFS= read -r type < "${'$'}node/type" 2>/dev/null || continue
                [ "${'$'}type" = Battery ] || continue
                name=${'$'}{node##*/}
                [ "${'$'}{#name}" -le 48 ] || continue
                temp=
                IFS= read -r temp < "${'$'}node/temp" 2>/dev/null
                [ "${'$'}{#temp}" -le 24 ] || temp=
                printf '%s\t%s\n' "${'$'}name" "${'$'}temp"
                count=${'$'}((count+1))
                [ "${'$'}count" -lt 16 ] || break
            done
            exit 0
        """.trimIndent()
        val process = try {
            ProcessBuilder("su", "-c", script).redirectError(ProcessBuilder.Redirect.to(File("/dev/null"))).start()
        } catch (_: IOException) {
            return Scan(emptyMap(), SensorText(R.string.root_unavailable))
        } catch (_: SecurityException) {
            return Scan(emptyMap(), SensorText(R.string.root_start_denied))
        }
        return try {
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                Scan(emptyMap(), SensorText(R.string.root_timeout))
            } else if (process.exitValue() != 0) {
                Scan(emptyMap(), SensorText(R.string.root_failed))
            } else {
                val supplies = process.inputStream.bufferedReader().useLines { lines ->
                    lines.mapNotNull { line ->
                        val fields = line.split('\t', limit = 2)
                        if (fields.size != 2 || !supplyName.matches(fields[0])) null
                        else fields[0] to fields[1].ifBlank { null }
                    }.take(16).toMap()
                }
                Scan(supplies, if (supplies.isEmpty()) SensorText(R.string.root_no_battery) else null)
            }
        } catch (_: IOException) {
            Scan(emptyMap(), SensorText(R.string.root_output_error))
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            Scan(emptyMap(), SensorText(R.string.root_interrupted))
        } finally {
            process.destroyForcibly()
        }
    }

    private data class Scan(val supplies: Map<String, String?>, val message: SensorText?)
}
