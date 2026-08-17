package com.agenticseek.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agenticseek.app.ui.ChatScreen
import com.agenticseek.app.ui.ChatViewModel
import com.agenticseek.app.ui.SettingsDialog
import com.agenticseek.app.ui.theme.AgenticSeekTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AgenticSeekTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()

                ChatScreen(
                    state = state,
                    onSend = viewModel::send,
                    onStop = viewModel::stop,
                    onOpenSettings = viewModel::openSettings,
                    onShare = { shareLastAnswer() }
                )

                if (state.showSettings) {
                    SettingsDialog(
                        currentUrl = state.backendUrl,
                        // Block dismissal until a backend exists, otherwise the
                        // app is a dead end on first launch.
                        canDismiss = state.backendUrl.isNotBlank(),
                        onDismiss = viewModel::dismissSettings,
                        onSave = viewModel::saveBackendUrl,
                        onTest = viewModel::testBackend
                    )
                }
            }
        }
    }

    /** Hands the latest answer (often a screenplay) to any other app. */
    private fun shareLastAnswer() {
        val text = viewModel.lastAgentAnswer() ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Share answer"))
    }
}
