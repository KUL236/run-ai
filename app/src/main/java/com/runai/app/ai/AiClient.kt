package com.runai.app.ai

import com.runai.app.data.Storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Talks to free OpenAI-compatible APIs. Tries Groq first, then OpenRouter.
 * Keys are typed by the user in Profile and stay only on the phone.
 */
object AiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private class Provider(val name: String, val url: String, val key: String, val models: List<String>)

    suspend fun chat(
        store: Storage,
        system: String,
        messages: List<Pair<String, String>>,
        maxTokens: Int = 700,
        temperature: Double = 0.6
    ): Result<String> = withContext(Dispatchers.IO) {
        val providers = ArrayList<Provider>()
        if (store.groqKey.isNotBlank()) {
            providers += Provider(
                "Groq", "https://api.groq.com/openai/v1/chat/completions", store.groqKey,
                listOf(store.groqModel, "llama-3.1-8b-instant").filter { it.isNotBlank() }.distinct()
            )
        }
        if (store.openRouterKey.isNotBlank()) {
            providers += Provider(
                "OpenRouter", "https://openrouter.ai/api/v1/chat/completions", store.openRouterKey,
                listOf(store.openRouterModel).filter { it.isNotBlank() }.distinct()
            )
        }
        if (providers.isEmpty()) {
            return@withContext Result.failure<String>(
                IllegalStateException("No API key yet. Open Profile and paste a free Groq or OpenRouter key.")
            )
        }
        val errors = ArrayList<String>()
        for (p in providers) {
            for (model in p.models) {
                try {
                    val text = call(p, model, system, messages, maxTokens, temperature)
                    if (text.isNotBlank()) return@withContext Result.success(text)
                    errors += "${p.name} / $model: empty reply"
                } catch (e: Exception) {
                    errors += "${p.name} / $model: ${e.message?.take(140)}"
                }
            }
        }
        Result.failure<String>(IllegalStateException(errors.joinToString("\n")))
    }

    private fun call(
        p: Provider,
        model: String,
        system: String,
        messages: List<Pair<String, String>>,
        maxTokens: Int,
        temperature: Double
    ): String {
        val msgs = JSONArray()
        msgs.put(JSONObject().put("role", "system").put("content", system))
        messages.forEach { msgs.put(JSONObject().put("role", it.first).put("content", it.second)) }
        val body = JSONObject()
            .put("model", model)
            .put("messages", msgs)
            .put("max_tokens", maxTokens)
            .put("temperature", temperature)

        val req = Request.Builder()
            .url(p.url)
            .addHeader("Authorization", "Bearer ${p.key}")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://runai.app")
            .addHeader("X-Title", "RunAI")
            .post(body.toString().toRequestBody(jsonType))
            .build()

        client.newCall(req).execute().use { resp ->
            val txt = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}: ${txt.take(160)}")
            val content = JSONObject(txt)
                .getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").optString("content", "")
            return content.trim()
        }
    }
}
