package com.humboshot.koillection

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.humboshot.koillection.auth.AuthStore
import com.humboshot.koillection.theme.KoillectionTheme
import com.humboshot.koillection.ui.common.ScreenshotMode
import kotlin.concurrent.thread

// The fingerprint prompt needs a FragmentActivity.
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ScreenshotMode.enableFrom(intent)
        setContent {
            KoillectionTheme {
                KoillectionApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The app can start in the background while the device is locked (the offline sync). Then the login
        // is not read yet. Read it now that the user sees the app.
        if (AuthStore.isLoggedIn.value == null) thread(name = "auth-load") { AuthStore.load() }
    }
}