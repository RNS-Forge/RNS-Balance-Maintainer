package com.rns.balancemaintainer.ui.components

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

enum class VoiceStylePreset(
    val id: String,
    val label: String,
    val description: String,
    val pitch: Float,
    val rate: Float,
    val preferredLocale: Locale
) {
    NATURAL(
        id = "NATURAL",
        label = "Natural (Recommended)",
        description = "Best high-quality voice at natural pitch & pace",
        pitch = 1.0f,
        rate = 0.96f,
        preferredLocale = Locale.US
    ),
    WARM_FEMALE(
        id = "WARM_FEMALE",
        label = "Warm & Friendly",
        description = "Soft, warm conversational tone",
        pitch = 1.03f,
        rate = 0.95f,
        preferredLocale = Locale.US
    ),
    CALM_MALE(
        id = "CALM_MALE",
        label = "Calm & Deep",
        description = "Steady, deeper natural voice",
        pitch = 0.90f,
        rate = 0.95f,
        preferredLocale = Locale.US
    ),
    CLEAR_INDIAN(
        id = "CLEAR_INDIAN",
        label = "Indian English",
        description = "Clear en-IN voice ideal for rupee amounts",
        pitch = 1.0f,
        rate = 0.96f,
        preferredLocale = Locale("en", "IN")
    ),
    BRITISH_CRISP(
        id = "BRITISH_CRISP",
        label = "British English",
        description = "Crisp en-GB natural voice",
        pitch = 1.0f,
        rate = 0.96f,
        preferredLocale = Locale.UK
    );

    companion object {
        fun fromId(id: String): VoiceStylePreset =
            entries.firstOrNull { it.id == id } ?: NATURAL
    }
}

data class VoiceOption(
    val name: String,
    val label: String,
    val localeTag: String,
    val qualityLabel: String,
    val isNetwork: Boolean,
    val qualityScore: Int
)

class VoiceCompanionManager(
    private val context: Context,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onResultText: (String) -> Unit,
    private val onErrorText: (String) -> Unit,
    private val onVoicesLoaded: (List<VoiceOption>) -> Unit = {},
    private val onSpeakingLinesChanged: (lines: List<String>, activeIndex: Int) -> Unit = { _, _ -> },
    private val onSpeakingWordChanged: (lineIndex: Int, wordStart: Int, wordEnd: Int) -> Unit = { _, _, _ -> },
    private val onSpeechCompleted: () -> Unit = {}
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var currentStyleId: String = VoiceStylePreset.NATURAL.id
    private var currentVoiceName: String = ""

    private var activeSessionToken: Long = 0L
    private var currentDisplayLines: List<String> = emptyList()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val parsed = parseUtteranceId(utteranceId) ?: return
                        if (parsed.first != activeSessionToken) return
                        mainHandler.post {
                            onSpeakingChanged(true)
                            onSpeakingLinesChanged(currentDisplayLines, parsed.second)
                            onSpeakingWordChanged(parsed.second, -1, -1)
                        }
                    }

                    override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                        val parsed = parseUtteranceId(utteranceId) ?: return
                        if (parsed.first != activeSessionToken) return
                        mainHandler.post {
                            onSpeakingWordChanged(parsed.second, start, end)
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        val parsed = parseUtteranceId(utteranceId) ?: return
                        if (parsed.first != activeSessionToken) return
                        if (parsed.second >= currentDisplayLines.lastIndex) {
                            mainHandler.post {
                                onSpeakingChanged(false)
                                onSpeakingLinesChanged(emptyList(), -1)
                                onSpeakingWordChanged(-1, -1, -1)
                                onSpeechCompleted()
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        val parsed = parseUtteranceId(utteranceId)
                        if (parsed != null && parsed.first != activeSessionToken) return
                        mainHandler.post {
                            onSpeakingChanged(false)
                            onSpeakingLinesChanged(emptyList(), -1)
                            onSpeakingWordChanged(-1, -1, -1)
                        }
                    }
                })
                applyVoiceSettings(currentStyleId, currentVoiceName)
                val loaded = getAvailableVoices()
                mainHandler.post { onVoicesLoaded(loaded) }
            }
        }
    }

    private fun parseUtteranceId(utteranceId: String?): Pair<Long, Int>? {
        if (utteranceId == null || !utteranceId.startsWith("rns_utt_")) return null
        val parts = utteranceId.removePrefix("rns_utt_").split("_")
        if (parts.size != 2) return null
        val token = parts[0].toLongOrNull() ?: return null
        val idx = parts[1].toIntOrNull() ?: return null
        return token to idx
    }

    fun applyVoiceSettings(styleId: String, voiceName: String) {
        currentStyleId = styleId
        currentVoiceName = voiceName
        val engine = tts
        if (!ttsReady || engine == null) return

        val preset = VoiceStylePreset.fromId(styleId)
        val installedVoices = installedEnglishVoices(engine)

        val chosenVoice: Voice? = if (voiceName.isNotBlank()) {
            installedVoices.firstOrNull { it.name == voiceName }
        } else {
            pickBestVoiceForPreset(installedVoices, preset)
        }

        if (chosenVoice != null) {
            engine.voice = chosenVoice
        } else {
            engine.language = preset.preferredLocale
        }

        val pitch = if (voiceName.isNotBlank()) 1.0f else preset.pitch
        engine.setPitch(pitch)
        engine.setSpeechRate(preset.rate)
    }

    fun getAvailableVoices(): List<VoiceOption> {
        val engine = tts
        if (!ttsReady || engine == null) return emptyList()
        return installedEnglishVoices(engine)
            .sortedWith(
                compareByDescending<Voice> { it.quality }
                    .thenBy { it.isNetworkConnectionRequired }
                    .thenBy { it.locale.country }
                    .thenBy { it.name }
            )
            .mapIndexed { index, voice ->
                val countryName = when (voice.locale.country.uppercase(Locale.ROOT)) {
                    "US" -> "US"
                    "IN" -> "India"
                    "GB", "UK" -> "UK"
                    "AU" -> "Australia"
                    "CA" -> "Canada"
                    else -> voice.locale.displayCountry.ifBlank { voice.locale.language.uppercase(Locale.ROOT) }
                }
                val qualityText = when {
                    voice.quality >= Voice.QUALITY_VERY_HIGH -> "Very High"
                    voice.quality >= Voice.QUALITY_HIGH -> "High Quality"
                    voice.quality >= Voice.QUALITY_NORMAL -> "Standard"
                    else -> "Basic"
                }
                val shortCode = voice.name
                    .substringAfter("-x-", "")
                    .substringBefore("-")
                    .ifBlank { "${index + 1}" }
                    .uppercase(Locale.ROOT)
                val networkTag = if (voice.isNetworkConnectionRequired) "Online" else "Offline"
                VoiceOption(
                    name = voice.name,
                    label = "English ($countryName) • $shortCode",
                    localeTag = voice.locale.toLanguageTag(),
                    qualityLabel = "$qualityText • $networkTag",
                    isNetwork = voice.isNetworkConnectionRequired,
                    qualityScore = voice.quality
                )
            }
    }

    private fun installedEnglishVoices(engine: TextToSpeech): List<Voice> {
        val all = engine.voices ?: return emptyList()
        return all.filter { voice ->
            voice.locale != null &&
                voice.locale.language.equals("en", ignoreCase = true) &&
                !voice.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }
    }

    private fun pickBestVoiceForPreset(voices: List<Voice>, preset: VoiceStylePreset): Voice? {
        if (voices.isEmpty()) return null

        val localeFiltered = when (preset) {
            VoiceStylePreset.CLEAR_INDIAN -> voices.filter {
                it.locale.country.equals("IN", ignoreCase = true)
            }.ifEmpty { voices }
            VoiceStylePreset.BRITISH_CRISP -> voices.filter {
                it.locale.country.equals("GB", ignoreCase = true)
            }.ifEmpty { voices }
            else -> voices.filter {
                it.locale.country.equals("US", ignoreCase = true) ||
                    it.locale.country.equals("GB", ignoreCase = true) ||
                    it.locale.country.equals("IN", ignoreCase = true)
            }.ifEmpty { voices }
        }

        val femaleHints = listOf("female", "woman", "tpf", "sfg", "iob", "samantha", "karen", "tpc")
        val maleHints = listOf("male", "man", "tpd", "sfb", "iol", "iom", "daniel", "arthur")

        val hinted = when (preset) {
            VoiceStylePreset.WARM_FEMALE -> localeFiltered.filter { v ->
                val n = v.name.lowercase(Locale.ROOT)
                femaleHints.any { it in n }
            }
            VoiceStylePreset.CALM_MALE -> localeFiltered.filter { v ->
                val n = v.name.lowercase(Locale.ROOT)
                maleHints.any { it in n }
            }
            else -> emptyList()
        }.ifEmpty { localeFiltered }

        return hinted.maxWithOrNull(
            compareBy<Voice> { it.quality }
                .thenBy { !it.isNetworkConnectionRequired }
                .thenBy { it.locale.country.equals(preset.preferredLocale.country, ignoreCase = true) }
        )
    }

    fun previewVoice(styleId: String, voiceName: String) {
        applyVoiceSettings(styleId, voiceName)
        speak("Hi! I am your friend Jaya, working as a banker and maintainer in RNS Banks.")
    }

    fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        val lines = buildDisplayLines(text)
            .map { formatLineForSpeech(it) }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return

        activeSessionToken = System.currentTimeMillis()
        val token = activeSessionToken
        currentDisplayLines = lines
        mainHandler.post {
            onSpeakingChanged(true)
            onSpeakingLinesChanged(lines, 0)
            onSpeakingWordChanged(0, -1, -1)
        }

        lines.forEachIndexed { idx, spokenLine ->
            val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts?.speak(spokenLine, queueMode, null, "rns_utt_${token}_$idx")
        }
    }

    fun stopSpeaking() {
        activeSessionToken = System.currentTimeMillis()
        currentDisplayLines = emptyList()
        tts?.stop()
        mainHandler.post {
            onSpeakingChanged(false)
            onSpeakingLinesChanged(emptyList(), -1)
            onSpeakingWordChanged(-1, -1, -1)
        }
    }

    private fun buildDisplayLines(raw: String): List<String> {
        val cleaned = raw
            .replace("```", " ")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(Regex("(?m)^#{1,6}\\s*"), "")
            .replace(Regex("(?m)^\\s*[-*_]{3,}\\s*$"), "")
            .replace(Regex("(?m)^\\s*[\\-*•]\\s+"), "")
            .trim()

        val result = mutableListOf<String>()
        cleaned.lines().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isNotEmpty()) {
                if (trimmed.length <= 140) {
                    result.add(trimmed)
                } else {
                    val sentences = trimmed.split(Regex("(?<=[.!?])\\s+"))
                    sentences.forEach { s ->
                        val st = s.trim()
                        if (st.isNotEmpty()) result.add(st)
                    }
                }
            }
        }
        return result.take(40)
    }

    private fun formatLineForSpeech(line: String): String {
        return line
            .replace(Regex("https?://\\S+"), "link")
            .replace("*", "")
            .replace("#", "")
            .replace("₹", "rupees ")
            .replace("%", " percent")
            .replace("&", " and ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onErrorText("Speech recognition is not available on this device.")
            return
        }
        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
            speechRecognizer = it
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onListeningChanged(true)
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                onListeningChanged(false)
            }
            override fun onError(error: Int) {
                onListeningChanged(false)
                onErrorText("Could not hear clearly. Please try again.")
            }
            override fun onResults(results: Bundle?) {
                onListeningChanged(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull()?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    onResultText(text)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        onListeningChanged(false)
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts?.shutdown()
        tts = null
    }
}
