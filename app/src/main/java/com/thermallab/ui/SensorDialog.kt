package com.thermallab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thermallab.R
import com.thermallab.sensors.DiscoveryMode
import com.thermallab.sensors.Reading
import com.thermallab.sensors.SensorSnapshot
import java.util.Locale
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.extra.SuperDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SensorDialog(
    show: MutableState<Boolean>,
    snapshot: SensorSnapshot?,
    locale: Locale,
    mode: DiscoveryMode,
    selectedFallback: String?,
    setDiscovery: (DiscoveryMode) -> Unit,
    selectFallback: (String?) -> Unit
) {
    val maxDetailHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() * 0.58f }
    var confirmRoot by rememberSaveable { mutableStateOf(false) }
    SuperDialog(
        show = show,
        title = stringResource(if (confirmRoot) R.string.root_title else R.string.sensor_diagnostics),
        onDismissRequest = {
            if (confirmRoot) confirmRoot = false else show.value = false
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (confirmRoot) {
                Label(stringResource(R.string.root_description))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(stringResource(R.string.cancel), { confirmRoot = false }, Modifier.weight(1f))
                    TextButton(
                        text = stringResource(R.string.root_request),
                        onClick = {
                            confirmRoot = false
                            setDiscovery(DiscoveryMode.ROOT)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary()
                    )
                }
            } else {
                Column(
                    Modifier.heightIn(max = maxDetailHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    DiagnosticReading(stringResource(R.string.android_temperature), snapshot?.androidTemperature, "0.1 °C", locale)
                    Label(stringResource(R.string.broadcast_explanation))
                    HorizontalDivider()
                    Text(stringResource(R.string.sysfs_discovery), style = MiuixTheme.textStyles.subtitle)
                    Label(stringResource(R.string.sysfs_explanation))
                    if (mode != DiscoveryMode.APP_ACCESS) {
                        TextButton(stringResource(R.string.scan_app), { setDiscovery(DiscoveryMode.APP_ACCESS) })
                    }
                    if (mode == DiscoveryMode.APP_ACCESS) {
                        TextButton(stringResource(R.string.scan_root), { confirmRoot = true })
                    }
                    if (mode != DiscoveryMode.OFF) {
                        TextButton(stringResource(R.string.stop_discovery), { setDiscovery(DiscoveryMode.OFF) })
                        snapshot?.discoveryStatus?.let { Label(it.localized()) }
                        val candidates = snapshot?.temperatureCandidates.orEmpty()
                        if (candidates.isEmpty() && snapshot?.discoveryStatus == null) Label(stringResource(R.string.scan_checking))
                        candidates.forEach { candidate ->
                            DiagnosticReading(valueText(candidate.reading, 1, "°C", locale), candidate.reading, "0.1 °C", locale)
                            Label(candidate.comparison.localized())
                            if (candidate.id == selectedFallback) {
                                TextButton(stringResource(R.string.clear_fallback), { selectFallback(null) })
                            } else if (candidate.eligible) {
                                TextButton(stringResource(R.string.select_fallback), { selectFallback(candidate.id) })
                            }
                        }
                        Label(stringResource(R.string.fallback_explanation))
                    }
                    HorizontalDivider()
                    DiagnosticReading(stringResource(R.string.battery_voltage), snapshot?.batteryVoltage, "mV", locale)
                    DiagnosticReading(stringResource(R.string.battery_current), snapshot?.batteryCurrent, "µA", locale)
                    Label(stringResource(R.string.current_sign))
                    DiagnosticReading(stringResource(R.string.battery_level), snapshot?.batteryLevel, stringResource(R.string.level_scale), locale)
                    HorizontalDivider()
                    DiagnosticReading(stringResource(R.string.cpu_utilization), snapshot?.cpuUtilization, stringResource(R.string.kernel_ticks), locale)
                    DiagnosticReading(stringResource(R.string.cpu_policy_peak), snapshot?.cpuFrequency, stringResource(R.string.policy_khz), locale)
                }
                TextButton(
                    text = stringResource(R.string.done),
                    onClick = { show.value = false },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary()
                )
            }
        }
    }
}

@Composable
private fun DiagnosticReading(title: String, reading: Reading?, rawUnit: String, locale: Locale) {
    Text(title, style = MiuixTheme.textStyles.subtitle)
    ReadingProvenance(reading, locale)
    reading?.raw?.let { Label(stringResource(R.string.raw_reading, rawUnit, it)) }
    reading?.detail?.let { Label(it.localized()) }
    if (reading?.value == null) ReadingStatus(reading)
}
