package com.thermallab.sensors

import com.thermallab.R
import java.io.File
import java.io.IOException

internal class CpuSource {
    private var previous: CpuTicks? = null

    fun utilization(): Reading {
        val file = File("/proc/stat")
        val line = readFirstLine(file)
        val at = observationTime()
        val current = line?.let(CpuTicks::parse)
        val before = previous
        previous = current
        val value = if (before != null && current != null) before.utilizationTo(current) else null
        return when {
            current == null -> Reading.unavailable(file.path, SensorText(R.string.cpu_counters_unavailable), at, line)
            value == null -> Reading.unavailable(file.path, SensorText(R.string.cpu_counters_waiting), at, line)
            else -> Reading(value, line, file.path, Validity.AVAILABLE, at)
        }
    }

    fun peakFrequency(): Reading {
        val directory = File("/sys/devices/system/cpu/cpufreq")
        val source = "${directory.path}/policy*/cpuinfo_cur_freq"
        val policies = listChildren(directory).orEmpty()
            .filter { it.name.matches(Regex("policy[0-9]+")) }
            .sortedBy { it.name }
        val readings = policies.mapNotNull { policy ->
            val khz = readFirstLine(File(policy, "cpuinfo_cur_freq"))?.toLongOrNull()
            if (khz != null && khz > 0) policy.name to khz else null
        }
        val at = observationTime()
        val peak = readings.maxOfOrNull { it.second }
            ?: return Reading.unavailable(source, SensorText(R.string.cpu_frequency_unavailable), at)
        return Reading(
            peak / 1_000.0,
            readings.joinToString(",") { (policy, khz) -> "$policy=$khz" },
            source, Validity.AVAILABLE, at,
            detail = SensorText(R.string.cpu_frequency_coverage, listOf(readings.size, policies.size))
        )
    }
}

internal data class CpuTicks(val counters: List<Long>) {
    fun utilizationTo(next: CpuTicks): Double? {
        val deltas = counters.zip(next.counters) { before, after -> after - before }
        if (deltas.any { it < 0 }) return null
        val total = deltas.sum()
        if (total <= 0) return null
        return 100.0 * (total - deltas[3] - deltas[4]) / total
    }

    companion object {
        fun parse(line: String): CpuTicks? {
            val fields = line.trim().split(Regex("\\s+"))
            if (fields.firstOrNull() != "cpu" || fields.size < 9) return null
            // Ignore guest and guest_nice. They are already counted in user and nice.
            val values = fields.drop(1).take(8).map { it.toLongOrNull() ?: return null }
            if (values.any { it < 0 }) return null
            return CpuTicks(values)
        }
    }
}

internal fun readFirstLine(file: File): String? = try {
    file.bufferedReader().use { it.readLine()?.trim() }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

internal fun listChildren(directory: File): List<File>? = try {
    directory.listFiles()?.toList()
} catch (_: SecurityException) {
    null
}
