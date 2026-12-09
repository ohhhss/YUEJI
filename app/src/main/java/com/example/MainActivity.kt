package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import com.example.ui.YueJiApp

class MainActivity : ComponentActivity() {

    private var pendingSharedImageUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)
        setContent {
            YueJiApp(
                pendingSharedImageUri = pendingSharedImageUri,
                onConsumeSharedImageUri = { pendingSharedImageUri = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(incoming: Intent?) {
        if (incoming == null || incoming.action != Intent.ACTION_SEND) return
        val mime = incoming.type ?: return
        if (!mime.startsWith("image/", ignoreCase = true)) return

        val streamUri = IntentCompat.getParcelableExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)
            ?: incoming.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            ?: return

        // Only accept safe content:// URIs granted by Android's share sheet
        if (!streamUri.scheme.equals("content", ignoreCase = true)) return

        pendingSharedImageUri = streamUri
        // Prevent re-triggering on configuration changes
        incoming.action = null
    }
}
