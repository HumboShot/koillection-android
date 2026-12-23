package com.humboshot.koillection.ui.common

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.annotation.ExperimentalCoilApi
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.humboshot.koillection.extension.buildUrl
import com.humboshot.koillection.offline.OfflineImages
import com.humboshot.koillection.offline.OfflineMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads a server-relative image path (e.g. `uploads/...`). The shared OkHttp client adds the token.
 * When the offline copy has the image, it loads from the device.
 *
 * @param offlineFallbackPath an image to show while offline when the copy does not have [path],
 *   for example the small thumbnail of a light copy on the item screen.
 */
@Composable
fun KoillectionImage(
    path: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    offlineFallbackPath: String? = null,
) {
    if (path.isNullOrEmpty()) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }
    if (ScreenshotMode.enabled) {
        ScreenshotMode.ImagePlaceholder(path, modifier)
        return
    }

    val offline by OfflineMode.isOffline.collectAsStateWithLifecycle()
    val data: Any = remember(path, offlineFallbackPath, offline) {
        OfflineImages.localFile(path, offline)
            ?: offlineFallbackPath?.takeIf { offline }?.let { OfflineImages.localFile(it, offline = true) }
            ?: path.buildUrl()
    }

    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(data)
            .crossfade(true)
            .build(),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

/** Removes cached images, which can show private items, after the user signs out. */
@OptIn(ExperimentalCoilApi::class)
suspend fun Context.clearImageCache() {
    imageLoader.memoryCache?.clear()
    withContext(Dispatchers.IO) { imageLoader.diskCache?.clear() }
}
