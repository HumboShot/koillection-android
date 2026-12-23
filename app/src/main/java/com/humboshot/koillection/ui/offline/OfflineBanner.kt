package com.humboshot.koillection.ui.offline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humboshot.koillection.offline.OfflineMode
import com.humboshot.koillection.offline.OfflineStore
import java.text.DateFormat
import java.util.Date

/** Shows that the screens show the offline copy, and how old the copy is. */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    val offline by OfflineMode.isOffline.collectAsStateWithLifecycle()
    val info by OfflineStore.info.collectAsStateWithLifecycle()
    if (!offline) return

    val synced = info?.let { formatSyncTime(it.syncedAt) }
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = buildString {
                    append("Offline. ")
                    if (synced != null) append("You see the copy from $synced. ")
                    append("You cannot make changes. Pull down to try again.")
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

fun formatSyncTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
