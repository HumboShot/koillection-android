package com.humboshot.koillection.offline

import android.content.Context
import java.io.File

/** Deletes the offline copy and stops its sync. The copy holds private items, so it goes with the login. */
suspend fun deleteOfflineCopyAfterLogout(context: Context) {
    OfflineSyncScheduler.cancelAll(context)
    OfflineSettings.setAutoSync(false)
    OfflineMode.markOnline()
    val hasCopy = context.getDatabasePath(OfflineDatabase.NAME).exists() ||
        File(context.filesDir, OfflineImages.DIRECTORY).list()?.isNotEmpty() == true
    if (hasCopy) OfflineSync.clear()
}
