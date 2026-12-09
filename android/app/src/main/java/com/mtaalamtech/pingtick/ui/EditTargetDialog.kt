package com.mtaalamtech.pingtick.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mtaalamtech.pingtick.data.CheckType
import com.mtaalamtech.pingtick.data.Target
import com.mtaalamtech.pingtick.data.typeForQuickAdd
import com.mtaalamtech.pingtick.data.validateHost

/** The fields of the add/edit form. A null [id] means a new target. */
data class TargetDraft(
    val id: String? = null,
    val name: String = "",
    val host: String = "",
    val type: CheckType = CheckType.PING,
    val interval: Int = 10,
    val tag: String = "",
) {
    companion object {
        fun from(t: Target) = TargetDraft(t.id, t.name, t.host, t.type, t.intervalSeconds, t.tag)
    }
}

private fun hostHint(type: CheckType) = when (type) {
    CheckType.PING -> "IP address or hostname, e.g. 192.168.1.1"
    CheckType.PORT -> "host:port, e.g. server:3306"
    CheckType.SSL -> "hostname, e.g. example.com (port 443 unless you add one)"
    CheckType.DNS -> "hostname to resolve, e.g. example.com"
}

@Composable
fun EditTargetDialog(
    draft: TargetDraft,
    existing: List<Target>,
    onDismiss: () -> Unit,
    onSave: (TargetDraft) -> Unit,
) {
    var name by remember { mutableStateOf(draft.name) }
    var host by remember { mutableStateOf(draft.host) }
    var type by remember { mutableStateOf(draft.type) }
    var typeChosen by remember { mutableStateOf(draft.id != null) }
    var interval by remember { mutableStateOf(draft.interval.toString()) }
    var tag by remember { mutableStateOf(draft.tag) }
    var showErrors by remember { mutableStateOf(false) }

    val hostError = validateHost(host, type)
    val duplicate = existing.any { it.id != draft.id && it.host.equals(host.trim(), ignoreCase = true) && it.type == type }
    val intervalValue = interval.toIntOrNull()
    val intervalError = if (intervalValue == null || intervalValue !in 5..86_400) "Between 5 and 86400 seconds." else null
    val valid = hostError == null && !duplicate && intervalError == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.id == null) "Add target" else "Edit target") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = host,
                    onValueChange = {
                        host = it
                        if (!typeChosen) type = typeForQuickAdd(it)
                    },
                    label = { Text("Host") },
                    placeholder = { Text(hostHint(type)) },
                    singleLine = true,
                    isError = showErrors && (hostError != null || duplicate),
                    supportingText = {
                        when {
                            showErrors && hostError != null -> Text(hostError)
                            duplicate -> Text("This host is already monitored with this check.")
                            else -> Text(hostHint(type))
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Check", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    CheckType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = {
                                type = option
                                typeChosen = true
                            },
                            label = { Text(option.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    placeholder = { Text("Office router") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = interval,
                        onValueChange = { interval = it.filter(Char::isDigit).take(5) },
                        label = { Text("Every (seconds)") },
                        singleLine = true,
                        isError = showErrors && intervalError != null,
                        supportingText = { if (showErrors && intervalError != null) Text(intervalError) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = tag,
                        onValueChange = { tag = it.take(30) },
                        label = { Text("Tag (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!valid) {
                    showErrors = true
                } else {
                    val cleanHost = host.trim()
                    onSave(
                        TargetDraft(
                            id = draft.id,
                            name = name.trim().ifEmpty { cleanHost },
                            host = cleanHost,
                            type = type,
                            interval = intervalValue!!,
                            tag = tag.trim(),
                        )
                    )
                }
            }) { Text(if (draft.id == null) "Add" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
