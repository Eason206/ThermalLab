package com.thermallab.ui

import android.os.PowerManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thermallab.R
import com.thermallab.sensors.DiscoveryMode
import com.thermallab.sensors.ObservationTime
import com.thermallab.sensors.Reading
import com.thermallab.sensors.SensorSnapshot
import com.thermallab.sensors.SensorText
import com.thermallab.sensors.Validity
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun Dashboard(
    snapshot: SensorSnapshot?,
    history: List<Reading>,
    mode: DiscoveryMode,
    selectedFallback: String?,
    toggleLanguage: () -> Unit,
    setDiscovery: (DiscoveryMode) -> Unit,
    selectFallback: (String?) -> Unit
) {
    var ambient by rememberSaveable { mutableStateOf("") }
    val showAmbient = rememberSaveable { mutableStateOf(false) }
    val showDiagnostics = rememberSaveable { mutableStateOf(false) }
    val locale = LocalResources.current.configuration.locales[0]
    val colors = MiuixTheme.colorScheme
    val scrollBehavior = MiuixScrollBehavior()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = stringResource(R.string.app_name),
                scrollBehavior = scrollBehavior,
                actions = {
                    HeaderAction(
                        stringResource(R.string.language_toggle),
                        stringResource(R.string.switch_language),
                        toggleLanguage
                    )
                    HeaderAction(stringResource(R.string.sensors)) { showDiagnostics.value = true }
                }
            )
        }
    ) { innerPadding ->
        Box(
            Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                Modifier.widthIn(max = 660.dp).fillMaxWidth().nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp)
            ) {
                item {
                    SmallTitle(stringResource(R.string.sensor_preview))
                    TemperatureCard(snapshot, history, locale)
                }
                item {
                    SmallTitle(stringResource(R.string.experiment))
                    Card(Modifier.fillMaxWidth()) {
                        ValueRow(stringResource(R.string.experiment_phase), stringResource(R.string.idle))
                        ListDivider()
                        ValueRow(stringResource(R.string.elapsed), "—")
                        ListDivider()
                        SuperArrow(
                            title = stringResource(R.string.ambient_temperature),
                            rightActions = {
                                Text(
                                    ambient.takeIf { it.isNotBlank() }?.let { "$it °C" }
                                        ?: stringResource(R.string.ambient_unset),
                                    color = colors.onSurfaceVariantActions
                                )
                            },
                            onClick = { showAmbient.value = true }
                        )
                    }
                }
                item {
                    SmallTitle(stringResource(R.string.battery))
                    Card(Modifier.fillMaxWidth()) {
                        MeasurementRow(R.string.battery_voltage, snapshot?.batteryVoltage, 3, "V", locale)
                        ListDivider()
                        MeasurementRow(R.string.battery_current, snapshot?.batteryCurrent, 1, "mA", locale)
                        ListDivider()
                        MeasurementRow(R.string.battery_level, snapshot?.batteryLevel, 0, "%", locale)
                    }
                }
                item {
                    val status = snapshot?.thermalStatus
                    val warning = (status ?: 0) >= PowerManager.THERMAL_STATUS_MODERATE
                    SmallTitle(stringResource(R.string.system_sensors))
                    Card(Modifier.fillMaxWidth()) {
                        MeasurementRow(R.string.cpu_utilization, snapshot?.cpuUtilization, 1, "%", locale)
                        ListDivider()
                        MeasurementRow(R.string.cpu_policy_peak, snapshot?.cpuFrequency, 1, "MHz", locale)
                        ListDivider()
                        ValueRow(
                            stringResource(R.string.thermal_status),
                            thermalStatus(status),
                            warning = warning,
                            summary = if (warning) stringResource(R.string.thermal_workload_warning) else null
                        )
                    }
                }
            }
        }
        AmbientDialog(showAmbient, ambient, locale) { ambient = it }
        SensorDialog(showDiagnostics, snapshot, locale, mode, selectedFallback, setDiscovery, selectFallback)
    }
}

@Composable
private fun TemperatureCard(snapshot: SensorSnapshot?, history: List<Reading>, locale: Locale) {
    val temperature = snapshot?.batteryTemperature
    val colors = MiuixTheme.colorScheme
    Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(horizontal = 22.dp, vertical = 18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.battery_temperature), style = MiuixTheme.textStyles.title4)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    temperature?.value?.let { String.format(locale, "%.1f", it) } ?: "—",
                    Modifier.alignByBaseline(),
                    fontSize = 58.sp,
                    lineHeight = 62.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "°C",
                    Modifier.alignByBaseline(),
                    color = colors.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.title2
                )
            }
            ReadingStatus(temperature)
            ReadingProvenance(temperature, locale)
            temperature?.detail?.let { Label(it.localized()) }
            HorizontalDivider()
            Text(stringResource(R.string.temperature_history), style = MiuixTheme.textStyles.subtitle)
            TemperatureChart(history, snapshot?.sampledAt)
        }
    }
}

@Composable
private fun MeasurementRow(label: Int, reading: Reading?, digits: Int, unit: String, locale: Locale) {
    val value = if (reading?.value != null) valueText(reading, digits, unit, locale)
    else stringResource(R.string.reading_unavailable)
    ValueRow(stringResource(label), value)
}

@Composable
private fun ValueRow(title: String, value: String, warning: Boolean = false, summary: String? = null) {
    val colors = MiuixTheme.colorScheme
    BasicComponent(title = title, summary = summary, rightActions = {
        Text(
            value,
            style = MiuixTheme.textStyles.body2,
            color = if (warning) colors.error else colors.onSurfaceVariantActions
        )
    })
}

@Composable
private fun ListDivider() = HorizontalDivider(Modifier.padding(horizontal = 18.dp))

@Composable
internal fun Label(text: String) {
    Text(text, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
}

@Composable
internal fun ReadingStatus(reading: Reading?) {
    val label = stringResource(when (reading?.validity) {
        Validity.AVAILABLE -> R.string.reading_changed
        Validity.UNVERIFIED -> R.string.reading_unverified
        Validity.STALE -> R.string.reading_stale
        Validity.UNAVAILABLE, null -> R.string.reading_unavailable
    })
    val colors = MiuixTheme.colorScheme
    Text(
        label,
        color = when (reading?.validity) {
            Validity.AVAILABLE -> colors.primary
            Validity.STALE -> colors.error
            else -> colors.onSurfaceVariantSummary
        },
        style = MiuixTheme.textStyles.footnote1
    )
}

@Composable
internal fun ReadingProvenance(reading: Reading?, locale: Locale) {
    if (reading == null) return
    Label(reading.source)
    reading.observedAt?.let { Label(stringResource(R.string.reading_observed_at, displayTime(it, locale))) }
    reading.lastChangedAt?.let { Label(stringResource(R.string.reading_changed_at, displayTime(it, locale))) }
}

internal fun valueText(reading: Reading?, digits: Int, unit: String, locale: Locale): String =
    reading?.value?.let { String.format(locale, "%.${digits}f", it) + " " + unit } ?: "—"

internal fun displayTime(time: ObservationTime, locale: Locale): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM, locale).format(Date(time.wallTimeMillis))

@Composable
private fun thermalStatus(status: Int?): String = stringResource(when (status) {
    PowerManager.THERMAL_STATUS_NONE -> R.string.thermal_none
    PowerManager.THERMAL_STATUS_LIGHT -> R.string.thermal_light
    PowerManager.THERMAL_STATUS_MODERATE -> R.string.thermal_moderate
    PowerManager.THERMAL_STATUS_SEVERE -> R.string.thermal_severe
    PowerManager.THERMAL_STATUS_CRITICAL -> R.string.thermal_critical
    PowerManager.THERMAL_STATUS_EMERGENCY -> R.string.thermal_emergency
    PowerManager.THERMAL_STATUS_SHUTDOWN -> R.string.thermal_shutdown
    else -> R.string.reading_unavailable
})

@Composable
private fun TemperatureChart(history: List<Reading>, sampledAt: ObservationTime?) {
    val points = history.mapNotNull { reading ->
        val time = reading.observedAt?.elapsedRealtimeNanos
        val value = reading.value
        if (time == null || value == null) null else time to value
    }
    if (points.isEmpty() || sampledAt == null) {
        Label(stringResource(R.string.chart_waiting))
        return
    }
    val end = sampledAt.elapsedRealtimeNanos
    val window = 300_000_000_000L
    val low = points.minOf { it.second } - 0.1
    val high = points.maxOf { it.second } + 0.1
    val colors = MiuixTheme.colorScheme
    val caption = stringResource(R.string.chart_range, low + 0.1, high - 0.1)
    Label(caption)
    Canvas(Modifier.fillMaxWidth().height(94.dp)) {
        for (line in 0..2) {
            val y = size.height * line / 2f
            drawLine(colors.dividerLine, Offset(0f, y), Offset(size.width, y))
        }
        for ((time, value) in points) {
            val x = (1.0 - (end - time).toDouble() / window).coerceIn(0.0, 1.0)
            val y = ((high - value) / (high - low)).coerceIn(0.0, 1.0)
            val radius = 3.dp.toPx()
            drawCircle(
                colors.primary, radius,
                Offset(radius + x.toFloat() * (size.width - 2 * radius), radius + y.toFloat() * (size.height - 2 * radius))
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Label(stringResource(R.string.chart_start))
        Label(stringResource(R.string.chart_now))
    }
}


@Composable
private fun HeaderAction(text: String, description: String = text, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
        minHeight = 48.dp,
        minWidth = 48.dp
    ) {
        Text(text, Modifier.padding(horizontal = 8.dp), color = MiuixTheme.colorScheme.primary,
            style = MiuixTheme.textStyles.button)
    }
}

@Composable
internal fun SensorText.localized(): String = stringResource(resource, *arguments.toTypedArray())
