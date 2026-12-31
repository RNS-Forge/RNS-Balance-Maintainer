package com.rns.balancemaintainer.edeath

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rns.balancemaintainer.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sqrt

class EdeathForegroundService : Service() {

    private enum class ListenState {
        IDLE,
        VAD_LISTENING,
        STT_LISTENING,
        PROCESSING,
        SPEAKING,
        STOPPED
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var state: ListenState = ListenState.IDLE
    private var vadJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var consecutiveErrors = 0
    private var lastPartialText = ""
    private var speakingSessionToken = 0L
    private var speakingLastChunkIdx = 0

    private lateinit var executor: EdeathCommandExecutor

    override fun onCreate() {
        super.onCreate()
        executor = EdeathCommandExecutor(applicationContext)
        createNotificationChannel()
        acquireWakeLock()
        initTts()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopEdeathService()
                return START_NOT_STICKY
            }
            ACTION_STOP_SPEAKING -> {
                stopSpeakingOnly()
                return START_STICKY
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            EdeathPreferences.setEnabled(this, false)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification("Listening for \"Edeath\"...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("Speech recognition unavailable on this device")
        }

        if (state == ListenState.IDLE || state == ListenState.STOPPED) {
            state = ListenState.IDLE
            scheduleWakeMonitoring(delayMs = 350L)
        }
        return START_STICKY
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RnsEdeath::WakeLock").apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun initTts() {
        tts = TextToSpeech(applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                val bestVoice = tts?.voices
                    ?.filter {
                        it.locale != null &&
                            it.locale.language.equals("en", ignoreCase = true) &&
                            !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                    }
                    ?.maxWithOrNull(compareBy<Voice> { it.quality }.thenBy { !it.isNetworkConnectionRequired })
                if (bestVoice != null) {
                    tts?.voice = bestVoice
                } else {
                    tts?.language = Locale.US
                }
                tts?.setPitch(1.0f)
                tts?.setSpeechRate(0.98f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post {
                            if (state != ListenState.STOPPED) {
                                state = ListenState.SPEAKING
                            }
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        val parsed = parseTtsId(utteranceId) ?: return
                        if (parsed.first != speakingSessionToken) return
                        if (parsed.second >= speakingLastChunkIdx) {
                            mainHandler.post {
                                if (state != ListenState.STOPPED) {
                                    state = ListenState.IDLE
                                    updateNotification("Listening for \"Edeath\"...")
                                    // Wait 850ms so speaker echo dies down before reopening mic
                                    scheduleWakeMonitoring(delayMs = 850L)
                                }
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            if (state != ListenState.STOPPED) {
                                state = ListenState.IDLE
                                updateNotification("Listening for \"Edeath\"...")
                                scheduleWakeMonitoring(delayMs = 600L)
                            }
                        }
                    }
                })
            }
        }
    }

    private fun parseTtsId(utteranceId: String?): Pair<Long, Int>? {
        if (utteranceId == null || !utteranceId.startsWith("edeath_")) return null
        val parts = utteranceId.removePrefix("edeath_").split("_")
        if (parts.size != 2) return null
        val token = parts[0].toLongOrNull() ?: return null
        val idx = parts[1].toIntOrNull() ?: return null
        return token to idx
    }

    private fun speak(text: String) {
        mainHandler.post {
            if (state == ListenState.STOPPED) return@post
            stopAllListening()
            if (!ttsReady || text.isBlank()) {
                state = ListenState.IDLE
                updateNotification("Listening for \"Edeath\"...")
                scheduleWakeMonitoring(delayMs = 500L)
                return@post
            }
            val chunks = splitIntoSpeechChunks(text, 320)
            if (chunks.isEmpty()) {
                state = ListenState.IDLE
                scheduleWakeMonitoring(delayMs = 500L)
                return@post
            }
            speakingSessionToken = System.currentTimeMillis()
            speakingLastChunkIdx = chunks.lastIndex
            val token = speakingSessionToken
            state = ListenState.SPEAKING
            updateNotification(text.take(60))
            chunks.forEachIndexed { idx, chunk ->
                val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                tts?.speak(chunk, mode, null, "edeath_${token}_$idx")
            }
        }
    }

    private fun splitIntoSpeechChunks(text: String, maxLen: Int): List<String> {
        val clean = text.trim()
        if (clean.length <= maxLen) return listOf(clean)
        val sentences = clean.split(Regex("(?<=[.!?])\\s+"))
        val out = mutableListOf<String>()
        val buf = StringBuilder()
        for (s in sentences) {
            if (s.isBlank()) continue
            if (buf.length + s.length + 1 > maxLen && buf.isNotEmpty()) {
                out.add(buf.toString().trim())
                buf.clear()
            }
            if (buf.isNotEmpty()) buf.append(' ')
            buf.append(s)
        }
        if (buf.isNotEmpty()) out.add(buf.toString().trim())
        return out
    }

    private fun stopSpeakingOnly() {
        mainHandler.post {
            tts?.stop()
            if (state != ListenState.STOPPED) {
                state = ListenState.IDLE
                updateNotification("Listening for \"Edeath\"...")
                scheduleWakeMonitoring(delayMs = 450L)
            }
        }
    }

    private fun scheduleWakeMonitoring(delayMs: Long) {
        if (state == ListenState.STOPPED || state == ListenState.PROCESSING || state == ListenState.SPEAKING) {
            return
        }
        mainHandler.removeCallbacks(wakeStartRunnable)
        mainHandler.postDelayed(wakeStartRunnable, delayMs)
    }

    private val wakeStartRunnable = Runnable {
        if (state == ListenState.IDLE) {
            startVadMonitor()
        }
    }

    private fun isPhoneCallActive(): Boolean {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        return am.mode == AudioManager.MODE_IN_CALL ||
            am.mode == AudioManager.MODE_IN_COMMUNICATION ||
            am.mode == AudioManager.MODE_RINGTONE
    }

    /**
     * Stage 1: Silent Voice-Activity Detection (VAD) using AudioRecord.
     * Avoids constant Google STT start/stop chimes when nobody is speaking.
     * Automatically releases AudioRecord and hands off to SpeechRecognizer once voice is detected.
     */
    @SuppressLint("MissingPermission")
    private fun startVadMonitor() {
        if (state != ListenState.IDLE) return
        if (isPhoneCallActive()) {
            scheduleWakeMonitoring(delayMs = 3000L)
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        state = ListenState.VAD_LISTENING
        vadJob?.cancel()
        vadJob = serviceScope.launch {
            val sampleRate = 16000
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            if (minBuf == AudioRecord.ERROR || minBuf == AudioRecord.ERROR_BAD_VALUE) {
                // Fallback directly to SpeechRecognizer if AudioRecord isn't supported
                mainHandler.post {
                    if (state == ListenState.VAD_LISTENING) {
                        state = ListenState.IDLE
                        startSpeechRecognizerCapture()
                    }
                }
                return@launch
            }

            val bufferSize = maxOf(minBuf, 3200)
            var recorder: AudioRecord? = null
            var voiceDetected = false

            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    bufferSize
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    recorder.release()
                    recorder = AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        channelConfig,
                        audioFormat,
                        bufferSize
                    )
                }

                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    mainHandler.post {
                        if (state == ListenState.VAD_LISTENING) {
                            state = ListenState.IDLE
                            startSpeechRecognizerCapture()
                        }
                    }
                    return@launch
                }

                recorder.startRecording()
                val audioBuffer = ShortArray(1600) // ~100ms frames
                var hotFrames = 0

                while (isActive && state == ListenState.VAD_LISTENING) {
                    if (isPhoneCallActive()) {
                        break
                    }
                    val read = recorder.read(audioBuffer, 0, audioBuffer.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = audioBuffer[i].toDouble()
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / read)
                        if (rms > 650.0) {
                            hotFrames += 1
                            if (hotFrames >= 2 || rms > 1300.0) {
                                voiceDetected = true
                                break
                            }
                        } else {
                            hotFrames = 0
                        }
                    } else {
                        delay(50L)
                    }
                }
            } catch (_: Throwable) {
                // Fallback to SpeechRecognizer below if needed
            } finally {
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
            }

            if (voiceDetected && state == ListenState.VAD_LISTENING) {
                mainHandler.postDelayed({
                    if (state == ListenState.VAD_LISTENING) {
                        state = ListenState.IDLE
                        startSpeechRecognizerCapture()
                    }
                }, 60L)
            } else if (state == ListenState.VAD_LISTENING) {
                mainHandler.post {
                    if (state == ListenState.VAD_LISTENING) {
                        state = ListenState.IDLE
                        scheduleWakeMonitoring(delayMs = 2000L)
                    }
                }
            }
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return null
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { rec ->
                rec.setRecognitionListener(recognitionListener)
            }
        }
        return speechRecognizer
    }

    private fun destroyRecognizer() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    private fun stopAllListening() {
        mainHandler.removeCallbacks(wakeStartRunnable)
        mainHandler.removeCallbacks(watchdogRunnable)
        vadJob?.cancel()
        vadJob = null
        runCatching { speechRecognizer?.cancel() }
    }

    private val watchdogRunnable = Runnable {
        if (state == ListenState.STT_LISTENING) {
            state = ListenState.IDLE
            destroyRecognizer()
            scheduleWakeMonitoring(delayMs = 500L)
        }
    }

    /**
     * Stage 2: Transcribes the spoken phrase after VAD detects speech.
     */
    private fun startSpeechRecognizerCapture() {
        if (state != ListenState.IDLE) return
        if (isPhoneCallActive()) {
            scheduleWakeMonitoring(delayMs = 3000L)
            return
        }
        val recognizer = ensureRecognizer()
        if (recognizer == null) {
            updateNotification("Speech recognition unavailable")
            scheduleWakeMonitoring(delayMs = 5000L)
            return
        }

        lastPartialText = ""
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 6000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
        }

        state = ListenState.STT_LISTENING
        mainHandler.removeCallbacks(watchdogRunnable)
        mainHandler.postDelayed(watchdogRunnable, 20000L)
        runCatching {
            recognizer.startListening(intent)
        }.onFailure {
            mainHandler.removeCallbacks(watchdogRunnable)
            state = ListenState.IDLE
            destroyRecognizer()
            scheduleWakeMonitoring(delayMs = 1200L)
        }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
        }

        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            if (state != ListenState.STT_LISTENING) return
            mainHandler.removeCallbacks(watchdogRunnable)
            val fallbackPartial = lastPartialText.trim()
            lastPartialText = ""
            if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                fallbackPartial.isNotBlank() &&
                wakeWordRegex.containsMatchIn(fallbackPartial)
            ) {
                handleHeardPhrase(fallbackPartial)
                return
            }
            state = ListenState.IDLE

            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    consecutiveErrors = 0
                    scheduleWakeMonitoring(delayMs = 250L)
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                SpeechRecognizer.ERROR_CLIENT -> {
                    consecutiveErrors += 1
                    destroyRecognizer()
                    val backoff = (800L * consecutiveErrors).coerceAtMost(4000L)
                    scheduleWakeMonitoring(delayMs = backoff)
                }
                SpeechRecognizer.ERROR_AUDIO,
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER -> {
                    consecutiveErrors += 1
                    val backoff = (1200L * consecutiveErrors).coerceAtMost(6000L)
                    scheduleWakeMonitoring(delayMs = backoff)
                }
                else -> {
                    scheduleWakeMonitoring(delayMs = 1000L)
                }
            }
        }

        override fun onResults(results: Bundle?) {
            if (state != ListenState.STT_LISTENING) return
            mainHandler.removeCallbacks(watchdogRunnable)
            consecutiveErrors = 0
            lastPartialText = ""
            val spoken = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()

            if (spoken.isBlank()) {
                state = ListenState.IDLE
                scheduleWakeMonitoring(delayMs = 250L)
                return
            }

            handleHeardPhrase(spoken)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (state != ListenState.STT_LISTENING) return
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotBlank()) {
                lastPartialText = partial
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private val wakeWordRegex = Regex("\\b(hey\\s+)?(edeath|e death|e-death|edith|edeth)\\b", RegexOption.IGNORE_CASE)

    private fun handleHeardPhrase(spoken: String) {
        if (!wakeWordRegex.containsMatchIn(spoken)) {
            // Wake word not heard: return cleanly to silent VAD monitoring
            state = ListenState.IDLE
            scheduleWakeMonitoring(delayMs = 250L)
            return
        }

        state = ListenState.PROCESSING
        stopAllListening()

        val command = spoken.replace(wakeWordRegex, "").trim().trimStart(',', ':', '.', ' ')
        if (command.isBlank()) {
            speak("Yes, I am listening.")
            return
        }

        val lowerCmd = command.lowercase(Locale.ROOT)
        if (lowerCmd == "stop" || lowerCmd == "stop speaking" || lowerCmd == "quiet" || lowerCmd == "cancel") {
            stopSpeakingOnly()
            return
        }

        updateNotification("Acting: ${command.take(50)}")
        serviceScope.launch {
            try {
                executor.execute(command) { reply ->
                    speak(reply)
                }
            } catch (_: Exception) {
                speak("Sorry, something went wrong with that command.")
            }
        }
    }

    private fun stopEdeathService() {
        state = ListenState.STOPPED
        mainHandler.removeCallbacksAndMessages(null)
        stopAllListening()
        destroyRecognizer()
        tts?.stop()
        releaseWakeLock()
        EdeathPreferences.setEnabled(this, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Edeath Background Assistant",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when Edeath is listening in the background"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val stopSpeakIntent = Intent(this, EdeathForegroundService::class.java).apply {
            action = ACTION_STOP_SPEAKING
        }
        val stopSpeakPending = PendingIntent.getService(
            this,
            1002,
            stopSpeakIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopServiceIntent = Intent(this, EdeathForegroundService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopServicePending = PendingIntent.getService(
            this,
            1001,
            stopServiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Edeath • Listening")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, "Stop Speaking", stopSpeakPending)
            .addAction(0, "Turn Off", stopServicePending)
            .build()
    }

    private fun updateNotification(statusText: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    override fun onDestroy() {
        state = ListenState.STOPPED
        mainHandler.removeCallbacksAndMessages(null)
        stopAllListening()
        destroyRecognizer()
        tts?.stop()
        tts?.shutdown()
        tts = null
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP_SERVICE = "com.rns.balancemaintainer.edeath.STOP"
        const val ACTION_STOP_SPEAKING = "com.rns.balancemaintainer.edeath.STOP_SPEAKING"
        private const val CHANNEL_ID = "edeath_listening_channel"
        private const val NOTIFICATION_ID = 9401
    }
}
