package com.agenticseek.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Result of one poll of the backend's current state.
 */
data class AgentAnswer(
    val done: Boolean,
    val answer: String,
    val reasoning: String,
    val agentName: String,
    val success: Boolean,
    val status: String,
    val uid: String,
    val blocks: List<AgentBlock>
)

data class AgentBlock(
    val toolType: String,
    val block: String,
    val feedback: String,
    val success: Boolean
)

class AgenticSeekApi {

    /**
     * Two clients with different read timeouts.
     *
     * POST /query blocks for the entire agent run, which routinely takes
     * minutes, so it needs a very long read timeout — OkHttp's 10s default
     * would abort every non-trivial task. The polling and health calls must
     * fail fast instead, so they use a short timeout.
     */
    private val longRunningClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.MINUTES)
        .writeTimeout(1, TimeUnit.MINUTES)
        .retryOnConnectionFailure(true)
        .build()

    private val shortClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private fun endpoint(baseUrl: String, path: String): String =
        baseUrl.trimEnd('/') + path

    suspend fun health(baseUrl: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(endpoint(baseUrl, "/health"))
                .get()
                .build()
            shortClient.newCall(request).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            false
        }
    }

    suspend fun query(baseUrl: String, prompt: String): AgentAnswer =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("query", prompt)
                .put("tts_enabled", false)
                .toString()

            val request = Request.Builder()
                .url(endpoint(baseUrl, "/query"))
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            longRunningClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw ApiException("Backend returned ${response.code}")
                }
                parseAnswer(body)
            }
        }

    suspend fun latestAnswer(baseUrl: String): AgentAnswer? =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(endpoint(baseUrl, "/latest_answer"))
                    .get()
                    .build()
                shortClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    parseAnswer(response.body?.string().orEmpty())
                }
            } catch (e: Exception) {
                null
            }
        }

    suspend fun stop(baseUrl: String) = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(endpoint(baseUrl, "/stop"))
                .get()
                .build()
            shortClient.newCall(request).execute().close()
        } catch (e: Exception) {
            // Best effort: the user can retry from the UI.
        }
    }

    private fun parseAnswer(body: String): AgentAnswer {
        val json = JSONObject(body)
        return AgentAnswer(
            // The API reports these as the strings "true"/"false".
            done = json.optString("done", "false").equals("true", ignoreCase = true),
            answer = json.optString("answer", ""),
            reasoning = json.optString("reasoning", ""),
            agentName = json.optString("agent_name", "Agent"),
            success = json.optString("success", "true").equals("true", ignoreCase = true),
            status = json.optString("status", ""),
            uid = json.optString("uid", ""),
            blocks = parseBlocks(json.optJSONObject("blocks"))
        )
    }

    private fun parseBlocks(blocks: JSONObject?): List<AgentBlock> {
        if (blocks == null) return emptyList()
        // Blocks arrive keyed by index ("0", "1", ...) rather than as an array.
        return blocks.keys().asSequence()
            .sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
            .mapNotNull { key ->
                blocks.optJSONObject(key)?.let { b ->
                    AgentBlock(
                        toolType = b.optString("tool_type", "unknown"),
                        block = b.optString("block", ""),
                        feedback = b.optString("feedback", ""),
                        success = b.optBoolean("success", true)
                    )
                }
            }
            .toList()
    }
}

class ApiException(message: String) : Exception(message)
