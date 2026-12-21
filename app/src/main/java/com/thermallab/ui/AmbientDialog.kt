package com.thermallab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.thermallab.R
import java.text.DecimalFormatSymbols
import java.util.Locale
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.extra.SuperDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun AmbientDialog(show: MutableState<Boolean>, ambient: String, locale: Locale, save: (String) -> Unit) {
    if (!show.value) return
    var draft by rememberSaveable { mutableStateOf(ambient) }
    val decimalSeparator = DecimalFormatSymbols.getInstance(locale).decimalSeparator
    val value = draft.trim().replace(decimalSeparator, '.').toDoubleOrNull()
    val invalid = draft.isNotBlank() && value?.isFinite() != true
    val close = { show.value = false }
    val confirm = {
        save(draft.trim())
        close()
    }

    SuperDialog(show = show, title = stringResource(R.string.ambient_temperature), onDismissRequest = close) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = { Label("°C") },
                borderColor = if (invalid) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (!invalid) confirm() })
            )
            Label(stringResource(if (invalid) R.string.invalid_ambient else R.string.manual_measurement))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(stringResource(R.string.cancel), close, Modifier.weight(1f))
                TextButton(
                    text = stringResource(R.string.done),
                    onClick = confirm,
                    modifier = Modifier.weight(1f),
                    enabled = !invalid,
                    colors = ButtonDefaults.textButtonColorsPrimary()
                )
            }
        }
    }
}
