package com.agenticseek.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.agenticseek.app.data.AgentBlock
import com.agenticseek.app.data.AgenticSeekApi
import com.agenticseek.app.data.SettingsStore
import com.agenticseek.app.service.AgentRunService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MessageRole { USER, AGENT, ERROR }

data class ChatMessage(
    val role: MessageRole,
    val content: String,
    val agentName: String? = null,
    val reasoning: String? = null
)

data class ChatUiState(
    val backendUrl: String = "",
    val isOnline: Boolean = false,
    val isBusy: Boolean = false,
    val status: String = "Ready",
    val messages: List<ChatMessage> = emptyList(),
    val blocks: List<AgentBlock> = emptyList(),
    val showSettings: Boolean = false
) {
    val needsBackendUrl: Boolean get() = backendUrl.isBlank()
}

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val api = AgenticSeekApi()
    private val settings = SettingsStore(app)

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    /** uids already appended, so repeated polls don't duplicate a message. */
    private val seenUids = mutableSetOf<String>()
    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            settings.backendUrl.collect { url ->
                _state.update { it.copy(backendUrl = url, showSettings = url.isBlank()) }
            }
        }
        startHealthLoop()
    }

    private fun startHealthLoop() {
        viewModelScope.launch {
            while (isActive) {
                val url = _state.value.backendUrl
                val online = if (url.isBlank()) false else api.health(url)
                _state.update { it.copy(isOnline = online) }
                delay(5_000)
            }
        }
    }

    fun openSettings() = _state.update { it.copy(showSettings = true) }

    fun dismissSettings() {
        // Never trap the user behind the sheet once a URL exists.
        if (_state.value.backendUrl.isNotBlank()) {
            _state.update { it.copy(showSettings = false) }
        }
    }

    fun saveBackendUrl(url: String) {
        viewModelScope.launch {
            settings.setBackendUrl(url)
            _state.update { it.copy(showSettings = false) }
        }
    }

    suspend fun testBackend(url: String): Boolean =
        api.health(SettingsStore.normalize(url))

    fun send(prompt: String) {
        val url = _state.value.backendUrl
        if (prompt.isBlank()) return
        if (url.isBlank()) {
            openSettings()
            return
        }
        if (_state.value.isBusy) return

        _state.update {
            it.copy(
                messages = it.messages + ChatMessage(MessageRole.USER, prompt),
                isBusy = true,
                status = "Sending..."
            )
        }

        // A run can outlast the app being foregrounded, so hold a foreground
        // service for its duration to stop the system reclaiming the process
        // and dropping the in-flight request.
        AgentRunService.start(getApplication(), "Sending...")

        // POST /query blocks until the whole run finishes, so progress is
        // streamed by polling /latest_answer alongside it — the same approach
        // the web client uses.
        startPolling(url)

        viewModelScope.launch {
            try {
                val result = api.query(url, prompt)
                appendAgentAnswer(
                    uid = result.uid,
                    answer = result.answer,
                    reasoning = result.reasoning,
                    agentName = result.agentName,
                    blocks = result.blocks
                )
                _state.update { it.copy(status = result.status.ifBlank { "Ready" }) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        messages = it.messages + ChatMessage(
                            MessageRole.ERROR,
                            e.message ?: "Failed to reach the backend."
                        )
                    )
                }
            } finally {
                stopPolling()
                AgentRunService.stop(getApplication())
                _state.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun startPolling(url: String) {
        stopPolling()
        pollJob = viewModelScope.launch {
            while (isActive) {
                val latest = api.latestAnswer(url)
                if (latest != null) {
                    _state.update {
                        it.copy(
                            status = latest.status.ifBlank { it.status },
                            blocks = if (latest.blocks.isNotEmpty()) latest.blocks else it.blocks
                        )
                    }
                    if (latest.answer.isNotBlank()) {
                        appendAgentAnswer(
                            uid = latest.uid,
                            answer = latest.answer,
                            reasoning = latest.reasoning,
                            agentName = latest.agentName,
                            blocks = latest.blocks
                        )
                    }
                }
                delay(3_000)
            }
        }
    }

    private fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    private fun appendAgentAnswer(
        uid: String,
        answer: String,
        reasoning: String,
        agentName: String,
        blocks: List<AgentBlock>
    ) {
        if (answer.isBlank()) return
        // De-duplicate on uid; fall back to comparing content when the backend
        // did not supply one.
        val key = uid.ifBlank { answer.hashCode().toString() }
        if (!seenUids.add(key)) return
        if (_state.value.messages.any { it.content == answer && it.role == MessageRole.AGENT }) {
            return
        }
        _state.update {
            it.copy(
                messages = it.messages + ChatMessage(
                    role = MessageRole.AGENT,
                    content = answer,
                    agentName = agentName,
                    reasoning = reasoning.ifBlank { null }
                ),
                blocks = if (blocks.isNotEmpty()) blocks else it.blocks
            )
        }
    }

    fun stop() {
        val url = _state.value.backendUrl
        viewModelScope.launch {
            api.stop(url)
            stopPolling()
            AgentRunService.stop(getApplication())
            _state.update { it.copy(isBusy = false, status = "Stopped") }
        }
    }

    /** Most recent agent reply, used for the share action. */
    fun lastAgentAnswer(): String? =
        _state.value.messages.lastOrNull { it.role == MessageRole.AGENT }?.content

    override fun onCleared() {
        super.onCleared()
        stopPolling()
    }
}
