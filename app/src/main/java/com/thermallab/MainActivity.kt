package com.thermallab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.thermallab.sensors.DiscoveryMode
import com.thermallab.sensors.Reading
import com.thermallab.sensors.SensorRepository
import com.thermallab.sensors.SensorSnapshot
import com.thermallab.ui.AppLanguage
import com.thermallab.ui.Dashboard
import com.thermallab.ui.ThermalLabTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private data class Options(val mode: DiscoveryMode = DiscoveryMode.OFF, val fallback: String? = null)

    private val options = MutableStateFlow(Options())
    private var snapshot by mutableStateOf<SensorSnapshot?>(null)
    private var previousTemperature: Reading? = null
    private var history by mutableStateOf<List<Reading>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                SensorRepository(applicationContext).use { repository ->
                    try {
                        options.collectLatest { requested ->
                            while (true) {
                                val sample = repository.sample(requested.mode, requested.fallback)
                                snapshot = sample
                                addHistory(sample)
                                delay(5_000L)
                            }
                        }
                    } finally {
                        options.value = Options()
                        snapshot = null
                        history = emptyList()
                        previousTemperature = null
                    }
                }
            }
        }
        setContent {
            val currentOptions by options.collectAsState()
            AppLanguage { toggleLanguage ->
                ThermalLabTheme {
                    Dashboard(
                        snapshot, history, currentOptions.mode, currentOptions.fallback,
                        toggleLanguage = toggleLanguage,
                        setDiscovery = ::setDiscovery,
                        selectFallback = { options.value = options.value.copy(fallback = it) }
                    )
                }
            }
        }
    }

    private fun setDiscovery(mode: DiscoveryMode) {
        snapshot = snapshot?.let {
            it.copy(batteryTemperature = it.androidTemperature, temperatureCandidates = emptyList(), discoveryStatus = null)
        }
        options.value = Options(mode)
    }

    private fun addHistory(sample: SensorSnapshot) {
        val cutoff = sample.sampledAt.elapsedRealtimeNanos - 300_000_000_000L
        val reading = sample.batteryTemperature
        val previous = previousTemperature
        previousTemperature = reading
        val sameSource = previous?.source == reading.source
        val recent = if (sameSource) {
            history.filter { (it.observedAt?.elapsedRealtimeNanos ?: Long.MIN_VALUE) >= cutoff }
        } else {
            emptyList()
        }
        if (reading.value != null && (!sameSource || previous.raw != reading.raw)) {
            val point = reading.copy(observedAt = reading.lastChangedAt ?: reading.observedAt)
            if ((point.observedAt?.elapsedRealtimeNanos ?: Long.MIN_VALUE) >= cutoff) {
                history = recent + point
                return
            }
        }
        history = recent
    }
}
