package com.humboshot.koillection.ui.offline

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humboshot.koillection.auth.AuthStore
import com.humboshot.koillection.offline.OfflineSettings
import com.humboshot.koillection.offline.OfflineStore
import com.humboshot.koillection.offline.OfflineSync
import com.humboshot.koillection.offline.OfflineSyncScheduler
import com.humboshot.koillection.offline.SyncMode
import kotlinx.coroutines.launch

/** The settings of the offline copy, on the profile screen. */
@Composable
fun OfflineSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mode by OfflineSettings.mode.collectAsStateWithLifecycle()
    val autoSync by OfflineSettings.autoSync.collectAsStateWithLifecycle()
    val info by OfflineStore.info.collectAsStateWithLifecycle()
    val status by OfflineSync.status.collectAsStateWithLifecycle()
    val fingerprintUnlock by AuthStore.fingerprintUnlock.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val busy = status is OfflineSync.Status.Running || status is OfflineSync.Status.Waiting

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Offline copy", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(
            text = "Keep a copy of your collections on this device, to look at them without internet. " +
                "Without internet the app shows the copy. You cannot make changes to it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Column(Modifier.selectableGroup()) {
            ModeOption(
                title = "Full",
                description = "All collections and items with their fields, tags and larger images.",
                selected = mode == SyncMode.FULL,
                enabled = !busy,
                onSelect = { OfflineSettings.setMode(SyncMode.FULL) }
            )
            ModeOption(
                title = "Light",
                description = "Only the names of collections and items, with small images. Uses less storage.",
                selected = mode == SyncMode.LIGHT,
                enabled = !busy,
                onSelect = { OfflineSettings.setMode(SyncMode.LIGHT) }
            )
        }

        Text(
            text = info?.let {
                val kind = if (it.mode == SyncMode.FULL) "Full" else "Light"
                val items = if (it.itemCount == 1) "1 item" else "${it.itemCount} items"
                "Last sync: ${formatSyncTime(it.syncedAt)}\n$kind copy, $items, ${Formatter.formatShortFileSize(context, it.sizeBytes)}"
            } ?: "There is no offline copy yet.",
            style = MaterialTheme.typography.bodyMedium
        )

        when (val current = status) {
            is OfflineSync.Status.Running -> {
                val text = if (current.total > 0) "${current.step} (${current.done} of ${current.total})" else current.step
                Text(text, style = MaterialTheme.typography.bodySmall)
                if (current.total > 0) {
                    LinearProgressIndicator(
                        progress = { current.done.toFloat() / current.total },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            OfflineSync.Status.Waiting -> Text("Waiting for a network connection…", style = MaterialTheme.typography.bodySmall)
            is OfflineSync.Status.Failed -> Text(
                current.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            OfflineSync.Status.Idle -> Unit
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (busy) {
                OutlinedButton(onClick = { OfflineSyncScheduler.cancelSyncNow(context) }) { Text("Stop sync") }
            } else {
                Button(onClick = { OfflineSyncScheduler.syncNow(context) }) { Text("Sync now") }
            }
            if (info != null && !busy) {
                TextButton(onClick = { confirmDelete = true }) { Text("Delete copy") }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Sync every day", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "Only on Wi-Fi, and when the battery is not low." + if (fingerprintUnlock && AuthStore.isDeviceSecure) {
                        " With fingerprint unlock on, the daily sync can fail when you have not opened the app for some time."
                    } else {
                        ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = autoSync,
                onCheckedChange = { enabled ->
                    OfflineSettings.setAutoSync(enabled)
                    OfflineSyncScheduler.setDailySync(context, enabled)
                },
                modifier = Modifier.padding(start = 16.dp)
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete the offline copy?") },
            text = { Text("The app then needs internet to show your collections. Your data on the server stays.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    OfflineSyncScheduler.cancelSyncNow(context)
                    scope.launch { OfflineSync.clear() }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ModeOption(title: String, description: String, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 4.dp)
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
