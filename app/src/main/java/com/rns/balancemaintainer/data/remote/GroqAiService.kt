package com.rns.balancemaintainer.data.remote

import com.rns.balancemaintainer.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GroqMessage(val role: String, val content: String)

@Serializable
data class GroqChatRequest(
    val model: String,
    val messages: List<GroqMessage>,
    val temperature: Double = 0.3,
    val max_tokens: Int = 768
)

@Serializable
data class GroqChoice(val message: GroqMessage)

@Serializable
data class GroqErrorDetail(val message: String? = null)

@Serializable
data class GroqChatResponse(
    val choices: List<GroqChoice> = emptyList(),
    val error: GroqErrorDetail? = null
)

@Singleton
class GroqAiService @Inject constructor() {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val httpClient = HttpClient(Android)

    private val defaultModelCandidates = listOf(
        "llama-3.1-8b-instant",
        "llama-3.3-70b-versatile",
        "qwen/qwen3-32b",
        "openai/gpt-oss-120b"
    )

    suspend fun askFinancialAssistant(
        prompt: String,
        ledgerContext: String,
        history: List<GroqMessage> = emptyList()
    ): Result<String> = runCatching {
        val apiKey = BuildConfig.GROQ_API_KEY
        if (apiKey.isBlank()) {
            return@runCatching "Groq AI is not configured. Add GROQ_API_KEY in secrets.properties."
        }

        val systemPrompt = """
            You are Jaya, a warm, friendly friend who works as a banker and balance maintainer at RNS Banks, helping the user inside the RNS Balance Maintainer Android application.
            Always respond in a natural, friendly, conversational, and helpful tone—like a trusted friend and personal banker.
            If asked who you are or to introduce yourself, say: "I am your friend Jaya, working as a banker and maintainer in RNS Banks."
            Do not use emojis.

            IMPORTANT FORMATTING RULE:
            Output clean plain text only. NEVER use markdown formatting symbols such as **, *, #, ##, ###, `, or ---. Write headings as plain text with a colon or on their own line, and use simple numbered lists (1., 2., 3.) or plain text lines.

            You can answer:
            1. Questions about the user's live Supabase database records (Masters, Persons, Balances, Added/Minus transactions, Stock & IPO investments).
            2. Questions about how to use the RNS Balance Maintainer platform:
               - Sidebar -> Add Masters -> Add Master (Master Name required; Bank Account & Bank Name optional).
               - Inside a Master: 3 tabs — Persons, Stock, and Transactions.
               - Clicking any Person card opens their detail view to Add (+) or Minus (-) amounts and view their transaction history.
               - Stock & IPO investments can be recorded under a Master or in Stock -> Invested, using either Self Amount or deducting from a Person's balance.
               - Settings tab lets you update your Display Name, customize Dashboard sections/persons, choose Jaya's voice, Clear All Data, or Sign Out.
            3. General financial, ledger, and balance calculation questions.

            Live Database & Account Context:
            $ledgerContext
        """.trimIndent()

        val messages = buildList {
            add(GroqMessage("system", systemPrompt))
            addAll(history.takeLast(8))
            add(GroqMessage("user", prompt))
        }

        requestWithModelFallback(apiKey, messages)
    }

    private suspend fun requestWithModelFallback(
        apiKey: String,
        messages: List<GroqMessage>
    ): String {
        val tried = linkedSetOf<String>()
        var lastError = "Unable to reach Groq AI."

        suspend fun tryModel(modelId: String): String? {
            if (!tried.add(modelId)) return null
            val requestBody = GroqChatRequest(
                model = modelId,
                messages = messages,
                temperature = 0.3,
                max_tokens = 768
            )
            val response = httpClient.post("https://api.groq.com/openai/v1/chat/completions") {
                header("Authorization", "Bearer $apiKey")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(requestBody))
            }
            val responseText = response.bodyAsText()
            if (response.status.isSuccess()) {
                val parsed = json.decodeFromString<GroqChatResponse>(responseText)
                val content = parsed.choices.firstOrNull()?.message?.content?.trim()
                if (!content.isNullOrBlank()) return sanitizePlainTextResponse(content)
            } else {
                val parsedErr = runCatching { json.decodeFromString<GroqChatResponse>(responseText) }.getOrNull()
                lastError = parsedErr?.error?.message ?: "HTTP ${response.status.value}"
                if (response.status.value == 401) {
                    throw IllegalStateException("Invalid Groq API key (HTTP 401)")
                }
            }
            return null
        }

        for (candidate in defaultModelCandidates) {
            val result = tryModel(candidate)
            if (result != null) return result
        }

        // Dynamic fallback: query active models available for this API key
        val liveModels = fetchLiveChatModels(apiKey)
        for (liveModel in liveModels) {
            val result = tryModel(liveModel)
            if (result != null) return result
        }

        throw IllegalStateException(lastError)
    }

    private suspend fun fetchLiveChatModels(apiKey: String): List<String> = runCatching {
        val resp = httpClient.get("https://api.groq.com/openai/v1/models") {
            header("Authorization", "Bearer $apiKey")
        }
        if (!resp.status.isSuccess()) return@runCatching emptyList()
        val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val data = root["data"] as? JsonArray ?: return@runCatching emptyList()
        val excludedTokens = listOf("whisper", "tts", "guard", "orpheus", "playai", "embed")
        data.mapNotNull { el ->
            val id = (el as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (id.isBlank() || excludedTokens.any { id.contains(it, ignoreCase = true) }) null else id
        }.sortedByDescending { id ->
            when {
                id.contains("120b") -> 4
                id.contains("qwen") -> 3
                id.contains("llama") -> 2
                else -> 1
            }
        }.take(5)
    }.getOrElse { emptyList() }

    private fun sanitizePlainTextResponse(raw: String): String {
        return raw
            .replace(Regex("```[a-zA-Z]*\\n?"), "")
            .replace("```", "")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(Regex("(?m)^\\s*#{1,6}\\s*"), "")
            .replace(Regex("(?m)^\\s*[-*_]{3,}\\s*$"), "")
            .replace(Regex("(?m)^\\s*\\*\\s+"), "• ")
            .replace("*", "")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }
}
