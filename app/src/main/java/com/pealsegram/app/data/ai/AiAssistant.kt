package com.pealsegram.app.data.ai

import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.domain.model.AiProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Minimal OpenAI-compatible chat completion client (DeepSeek / OpenAI).
 * Requests are sent directly from the device; no server-side proxy is used.
 */
class AiAssistant(private val settings: SettingsRepository) {

    suspend fun translate(text: String, targetLanguage: String = "русский"): Result<String> =
        ask(
            system = "Ты профессиональный переводчик. Переводи только текст, без пояснений.",
            prompt = "Переведи на $targetLanguage:\n\n$text"
        )

    suspend fun summarize(text: String): Result<String> =
        ask(
            system = "Ты кратко summarise-ишь переписку. Максимум 5 пунктов, без воды.",
            prompt = "Суммируй ключевые договорённости:\n\n$text"
        )

    suspend fun generateReply(conversation: String, tone: String = "дружелюбный"): Result<String> =
        ask(
            system = "Ты помогаешь написать ответ в мессенджере. Стиль: $tone. " +
                "Верни только текст ответа.",
            prompt = "Переписка:\n\n$conversation\n\nНапиши короткий ответ."
        )

    suspend fun ask(system: String, prompt: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val current = settings.current()
            val apiKey = current.aiApiKey.trim()
            require(apiKey.isNotBlank()) {
                "Добавьте API-ключ ${current.aiProvider.name} в настройках ИИ."
            }
            val base = current.aiBaseUrl.trim().ifBlank {
                when (current.aiProvider) {
                    AiProvider.DEEPSEEK -> "https://api.deepseek.com"
                    AiProvider.OPENAI -> "https://api.openai.com"
                }
            }.trimEnd('/')
            val endpoint = if (base.endsWith("/v1")) "$base/chat/completions"
            else "$base/v1/chat/completions"
            val model = current.aiModel.ifBlank {
                when (current.aiProvider) {
                    AiProvider.DEEPSEEK -> "deepseek-chat"
                    AiProvider.OPENAI -> "gpt-4o-mini"
                }
            }
            val body = JSONObject()
                .put("model", model)
                .put("temperature", 0.4)
                .put("max_tokens", 700)
                .put(
                    "messages",
                    JSONArray()
                        .put(JSONObject().put("role", "system").put("content", system))
                        .put(
                            JSONObject().put("role", "user")
                                .put("content", prompt.take(12_000))
                        )
                )
                .toString()

            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            connection.disconnect()
            if (code !in 200..299) {
                val message = runCatching {
                    JSONObject(response).optJSONObject("error")?.optString("message")
                }.getOrNull()
                error("HTTP $code: ${message ?: response.take(300)}")
            }
            val parsed = JSONObject(response)
            parsed.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
        }
    }
}
