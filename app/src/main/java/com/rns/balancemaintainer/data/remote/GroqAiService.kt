package com.rns.balancemaintainer.data.remote

import com.rns.balancemaintainer.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GroqMessage(val role: String, val content: String)

@Serializable
data class GroqChatRequest(
    val model: String = "llama-3.3-70b-versatile",
    val messages: List<GroqMessage>,
    val temperature: Double = 0.3,
    val max_tokens: Int = 512
)

@Serializable
data class GroqChoice(val message: GroqMessage)

@Serializable
data class GroqChatResponse(val choices: List<GroqChoice> = emptyList())

@Singleton
class GroqAiService @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = HttpClient(Android)

    suspend fun askFinancialAssistant(
        prompt: String,
        ledgerContext: String
    ): Result<String> = runCatching {
        val apiKey = BuildConfig.GROQ_API_KEY
        if (apiKey.isBlank()) {
            return@runCatching "Groq AI is not configured. Add GROQ_API_KEY in secrets.properties."
        }

        val systemPrompt = """
            You are RNS AI, a professional financial balance maintainer assistant.
            Use strictly professional language with no emojis.
            Help the user analyze balances held for source persons, transfers to target persons and banks, and cash flow.
            Current Ledger Context:
            $ledgerContext
        """.trimIndent()

        val requestBody = GroqChatRequest(
            messages = listOf(
                GroqMessage("system", systemPrompt),
                GroqMessage("user", prompt)
            )
        )

        val responseText = httpClient.post("https://api.groq.com/openai/v1/chat/completions") {
            header("Authorization", "Bearer $apiKey")
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(requestBody))
        }.bodyAsText()

        val parsed = json.decodeFromString<GroqChatResponse>(responseText)
        parsed.choices.firstOrNull()?.message?.content?.trim()
            ?: "No response generated from RNS AI."
    }
}
