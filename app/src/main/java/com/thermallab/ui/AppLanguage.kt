package com.thermallab.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.edit
import java.util.Locale

@Composable
fun AppLanguage(content: @Composable (toggleLanguage: () -> Unit) -> Unit) {
    val context = LocalContext.current
    val deviceConfiguration = LocalConfiguration.current
    val preferences = remember(context) { context.getSharedPreferences("appearance", 0) }
    var choice by remember(preferences) { mutableStateOf(preferences.getString("language", null)) }
    val language = choice ?: if (deviceConfiguration.locales[0].language == "zh") "zh-CN" else "en"
    val localizedResources = remember(context, deviceConfiguration, language) {
        val configuration = Configuration(deviceConfiguration)
        configuration.setLocale(Locale.forLanguageTag(language))
        context.createConfigurationContext(configuration).resources
    }

    CompositionLocalProvider(LocalResources provides localizedResources) {
        content {
            val next = if (language == "en") "zh-CN" else "en"
            preferences.edit { putString("language", next) }
            choice = next
        }
    }
}
