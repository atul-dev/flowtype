package app.flowtype.llm

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * A minimal client for the OpenAI-style chat endpoint that Gemini, Groq, Ollama and others
 * offer. Sends text only, never audio, and only when the user switched AI cleanup on.
 */
class LlmClient(private val baseUrl: String, private val apiKey: String, private val model: String) {

    /** Blocking. Returns null on any failure, so that the rule-based text is used instead. */
    fun complete(system: String, text: String): String? = runCatching {
        val url = URL(baseUrl.trimEnd('/') + "/chat/completions")
        require(url.protocol == "https" || url.host == "127.0.0.1" || url.host == "localhost") {
            "Only HTTPS, or a model on this phone"
        }
        val body = JSONObject()
            .put("model", model)
            .put("temperature", 0.2)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", text)),
            )
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 5_000
            connection.readTimeout = 12_000
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            if (apiKey.isNotBlank()) connection.setRequestProperty("Authorization", "Bearer $apiKey")
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            if (connection.responseCode != 200) return@runCatching null
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
