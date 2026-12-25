package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.example.core.PulseNotificationManager
import com.example.core.configureAppCheck
import com.example.ui.ChenuxRootApp

data class PulseDeepLink(
    val openPulse: Boolean = false,
    val storyId: String? = null,
    val eventKey: Long = 0L
)

class MainActivity : ComponentActivity() {
    private val deepLinkState = mutableStateOf(PulseDeepLink())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or Firebase operations
        configureAppCheck(this, intent)
        PulseNotificationManager.ensureChannels(this)
        consumeDeepLink(intent)

        enableEdgeToEdge()
        setContent {
            ChenuxRootApp(
                deepLink = deepLinkState.value,
                onDeepLinkHandled = { deepLinkState.value = PulseDeepLink() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeDeepLink(intent)
    }

    private fun consumeDeepLink(intent: Intent?) {
        intent ?: return
        val storyId = intent.getStringExtra(PulseNotificationManager.EXTRA_PULSE_STORY_ID)?.takeIf { it.isNotBlank() }
        val openPulse = intent.getBooleanExtra(PulseNotificationManager.EXTRA_OPEN_PULSE, false) || storyId != null
        if (openPulse) {
            deepLinkState.value = PulseDeepLink(
                openPulse = true,
                storyId = storyId,
                eventKey = System.currentTimeMillis()
            )
        }
    }
}
