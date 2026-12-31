package com.rns.balancemaintainer.edeath

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import com.rns.balancemaintainer.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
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
import java.util.Locale

@Serializable
private data class EdeathGroqMsg(val role: String, val content: String)

@Serializable
private data class EdeathGroqReq(
    val model: String,
    val messages: List<EdeathGroqMsg>,
    val temperature: Double = 0.4,
    val max_tokens: Int = 600
)

@Serializable
private data class EdeathGroqChoice(val message: EdeathGroqMsg)

@Serializable
private data class EdeathGroqResp(val choices: List<EdeathGroqChoice> = emptyList())

/**
 * Executes Android device controls, app launches, messaging, UPI payment handoff
 * (PIN always entered by user), and personal AI queries with zero app DB access.
 */
class EdeathCommandExecutor(private val context: Context) {

    private val httpClient = HttpClient(Android)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val memoryHistory = mutableListOf<EdeathGroqMsg>()
    private val modelCandidates = listOf(
        "llama-3.3-70b-versatile",
        "llama-3.1-8b-instant",
        "qwen/qwen3-32b",
        "openai/gpt-oss-120b"
    )

    private var isTorchOn = false

    suspend fun execute(command: String, speak: (String) -> Unit) {
        val raw = command.trim()
        val lower = raw.lowercase(Locale.ROOT)

        when {
            // 1. Flashlight / Torch
            "flash" in lower || "torch" in lower -> {
                val targetState = when {
                    "off" in lower || "disable" in lower || "stop" in lower -> false
                    "on" in lower || "enable" in lower || "start" in lower -> true
                    else -> !isTorchOn
                }
                val ok = setFlashlight(targetState)
                if (ok) isTorchOn = targetState
                speak(
                    if (ok) "Flashlight turned ${if (targetState) "on" else "off"}."
                    else "Could not control flashlight on this device."
                )
            }

            // 2. Hotspot / Wi-Fi / Bluetooth / Mobile Data / DND / Airplane
            "hotspot" in lower -> {
                toggleTileOrOpenSettings(
                    keywords = listOf("hotspot", "tethering"),
                    fallbackAction = Settings.ACTION_WIRELESS_SETTINGS,
                    label = "Hotspot",
                    speak = speak
                )
            }
            "wifi" in lower || "wi-fi" in lower -> {
                toggleTileOrOpenSettings(
                    keywords = listOf("wi-fi", "wifi", "internet"),
                    fallbackAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Settings.Panel.ACTION_INTERNET_CONNECTIVITY
                    } else {
                        Settings.ACTION_WIFI_SETTINGS
                    },
                    label = "Wi-Fi",
                    speak = speak
                )
            }
            "bluetooth" in lower -> {
                toggleTileOrOpenSettings(
                    keywords = listOf("bluetooth"),
                    fallbackAction = Settings.ACTION_BLUETOOTH_SETTINGS,
                    label = "Bluetooth",
                    speak = speak
                )
            }
            "mobile data" in lower || "data" in lower && ("on" in lower || "off" in lower) -> {
                toggleTileOrOpenSettings(
                    keywords = listOf("mobile data", "cellular", "internet"),
                    fallbackAction = Settings.ACTION_DATA_ROAMING_SETTINGS,
                    label = "Mobile Data",
                    speak = speak
                )
            }
            "do not disturb" in lower || "dnd" in lower -> {
                toggleTileOrOpenSettings(
                    keywords = listOf("do not disturb"),
                    fallbackAction = Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
                    label = "Do Not Disturb",
                    speak = speak
                )
            }

            // 3. Volume controls
            "volume up" in lower || "increase volume" in lower -> {
                adjustVolume(AudioManager.ADJUST_RAISE)
                speak("Volume increased.")
            }
            "volume down" in lower || "decrease volume" in lower || "lower volume" in lower -> {
                adjustVolume(AudioManager.ADJUST_LOWER)
                speak("Volume decreased.")
            }
            "mute" in lower || "silent" in lower -> {
                adjustVolume(AudioManager.ADJUST_MUTE)
                speak("Phone muted.")
            }
            "unmute" in lower -> {
                adjustVolume(AudioManager.ADJUST_UNMUTE)
                speak("Phone unmuted.")
            }

            // 4. Read Messages
            ("read" in lower || "check" in lower || "any" in lower) && ("message" in lower || "notification" in lower || "whatsapp" in lower || "sms" in lower) -> {
                handleReadMessages(lower, speak)
            }

            // 5. UPI Payment (User always enters PIN)
            lower.startsWith("pay ") || "upi" in lower || ("send" in lower && ("rupees" in lower || "rs" in lower || "₹" in lower)) -> {
                handlePaymentCommand(raw, lower, speak)
            }

            // 6. Send message via app (WhatsApp / SMS / etc.)
            lower.startsWith("message ") || lower.startsWith("send message") || lower.startsWith("whatsapp ") || lower.startsWith("sms ") -> {
                handleMessagingCommand(raw, lower, speak)
            }

            // 7. System navigation & utility actions
            "go home" in lower || lower == "home" -> {
                val ok = EdeathAccessibilityService.instance?.performSystemAction(AccessibilityService.GLOBAL_ACTION_HOME) == true
                if (!ok) openHomeFallback()
                speak("Going home.")
            }
            "go back" in lower || lower == "back" -> {
                val ok = EdeathAccessibilityService.instance?.performSystemAction(AccessibilityService.GLOBAL_ACTION_BACK) == true
                speak(if (ok) "Going back." else "Enable Edeath Accessibility in Settings for Back navigation.")
            }
            "screenshot" in lower || "take screenshot" in lower -> {
                val ok = EdeathAccessibilityService.instance?.takeScreenshotAction() == true
                speak(if (ok) "Screenshot taken." else "Enable Edeath Accessibility in Settings to take screenshots.")
            }
            "lock screen" in lower || "lock phone" in lower || "lock the phone" in lower -> {
                val ok = EdeathAccessibilityService.instance?.lockPhone() == true
                speak(if (ok) "Locking screen." else "Enable Edeath Accessibility in Settings to lock the phone.")
            }
            "camera" in lower && ("open" in lower || "take photo" in lower || "selfie" in lower) -> {
                val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }
                speak("Opening camera.")
            }

            // 8. Open any installed app (e.g. "open YouTube", "open Spotify", "open Instagram")
            lower.startsWith("open ") || lower.startsWith("launch ") || lower.startsWith("start ") -> {
                val appQuery = raw
                    .replaceFirst(Regex("^(open|launch|start)\\s+", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\b(the|app|please|for me)\\b", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim()
                if (appQuery.isNotBlank() && launchAppByName(appQuery)) {
                    speak("Opening $appQuery.")
                } else {
                    speak("I couldn't find an app named $appQuery on your phone.")
                }
            }

            // 9. Play / Search in YouTube or Google
            "youtube" in lower -> {
                val query = raw
                    .replace(Regex("on youtube|youtube|search|play", RegexOption.IGNORE_CASE), "")
                    .trim()
                val uri = if (query.isNotBlank()) {
                    Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
                } else {
                    Uri.parse("https://www.youtube.com")
                }
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                speak(if (query.isNotBlank()) "Searching $query on YouTube." else "Opening YouTube.")
            }

            // 10. General personal AI assistant (zero app DB connectivity)
            else -> {
                val reply = askPersonalAi(raw)
                speak(reply)
            }
        }
    }

    private fun setFlashlight(enabled: Boolean): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            cm.setTorchMode(cameraId, enabled)
            true
        }.getOrDefault(false)
    }

    private fun toggleTileOrOpenSettings(
        keywords: List<String>,
        fallbackAction: String,
        label: String,
        speak: (String) -> Unit
    ) {
        val acc = EdeathAccessibilityService.instance
        if (acc != null) {
            acc.toggleQuickSettingsTile(keywords) { clicked ->
                if (clicked) {
                    speak("$label toggled.")
                } else {
                    runCatching {
                        context.startActivity(Intent(fallbackAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    speak("Opened $label settings.")
                }
            }
        } else {
            runCatching {
                context.startActivity(Intent(fallbackAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            speak("Opened $label settings. Enable Edeath Accessibility for one-step toggling.")
        }
    }

    private fun adjustVolume(direction: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }

    private fun handleReadMessages(lower: String, speak: (String) -> Unit) {
        if (!EdeathNotificationListener.isPermissionGranted(context)) {
            speak("Notification access is not enabled for Edeath. Please enable Edeath Message Reader in Settings.")
            return
        }
        val messages = EdeathNotificationListener.getRecentMessages(5)
        val filtered = when {
            "whatsapp" in lower -> messages.filter { it.appName.contains("whatsapp", ignoreCase = true) }
            "sms" in lower || "text" in lower -> messages.filter {
                it.appName.contains("message", ignoreCase = true) || it.appName.contains("sms", ignoreCase = true)
            }
            else -> messages
        }
        if (filtered.isEmpty()) {
            speak("You have no recent unread messages right now.")
            return
        }
        val summary = filtered.take(3).joinToString(". ") { msg ->
            "On ${msg.appName}, ${msg.sender} says: ${msg.body}"
        }
        speak(summary)
    }

    private fun handlePaymentCommand(raw: String, lower: String, speak: (String) -> Unit) {
        val amountMatch = Regex("(\\d+(?:\\.\\d{1,2})?)").find(raw)
        val amount = amountMatch?.groupValues?.get(1)
        val upiMatch = Regex("([a-zA-Z0-9._-]+@[a-zA-Z0-9]+)").find(raw)
        val upiId = upiMatch?.groupValues?.get(1).orEmpty()

        val targetPkg = when {
            "supermoney" in lower || "super money" in lower -> "money.super.payments"
            "gpay" in lower || "google pay" in lower -> "com.google.android.apps.nbu.paisa.user"
            "phonepe" in lower -> "com.phonepe.app"
            "paytm" in lower -> "net.one97.paytm"
            else -> null
        }

        if (upiId.isNotBlank() && amount != null) {
            val uri = Uri.Builder()
                .scheme("upi")
                .authority("pay")
                .appendQueryParameter("pa", upiId)
                .appendQueryParameter("pn", upiId.substringBefore("@"))
                .appendQueryParameter("am", amount)
                .appendQueryParameter("cu", "INR")
                .build()
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (targetPkg != null) setPackage(targetPkg)
            }
            val launched = runCatching { context.startActivity(intent); true }.getOrDefault(false)
            if (launched) {
                speak("Opening payment of $amount rupees to $upiId. Please enter your UPI PIN to complete.")
            } else {
                speak("Could not open the payment app.")
            }
        } else {
            val pkg = targetPkg ?: "money.super.payments"
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                ?: context.packageManager.getLaunchIntentForPackage("com.google.android.apps.nbu.paisa.user")
                ?: context.packageManager.getLaunchIntentForPackage("com.phonepe.app")
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                speak("Opening your payment app. Please select the contact and enter your UPI PIN.")
            } else {
                speak("No UPI payment app found on your device.")
            }
        }
    }

    private fun handleMessagingCommand(raw: String, lower: String, speak: (String) -> Unit) {
        val bodyText = raw
            .replaceFirst(Regex("^(send message|message|whatsapp|sms)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(on|via|in)\\s+(whatsapp|sms|messages)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()

        if ("whatsapp" in lower) {
            val waIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_TEXT, bodyText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching { context.startActivity(waIntent); true }.getOrDefault(false)
            if (launched) {
                EdeathAccessibilityService.instance?.scheduleAutoTap("Send")
                speak("Opening WhatsApp with your message.")
            } else {
                speak("WhatsApp is not installed.")
            }
            return
        }

        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
            putExtra("sms_body", bodyText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(smsIntent) }
        speak("Opening Messages with your text.")
    }

    private fun launchAppByName(appName: String): Boolean {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val target = appName.lowercase(Locale.ROOT).trim()
        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase(Locale.ROOT) == target
        } ?: apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase(Locale.ROOT).contains(target)
        } ?: return false

        val launchIntent = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return true
    }

    private fun openHomeFallback() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(home)
    }

    private suspend fun askPersonalAi(prompt: String): String {
        val apiKey = BuildConfig.GROQ_API_KEY
        if (apiKey.isBlank()) {
            return "I heard you, but AI key is not configured."
        }
        val systemMsg = EdeathGroqMsg(
            role = "system",
            content = "You are Edeath, a smart, helpful personal Android AI voice assistant. You are completely separate from any banking app and have zero access to any database. Give a clear, accurate, direct, and complete answer in plain spoken English with no markdown symbols (*, **, #, `) and no emojis."
        )
        val conversation = buildList {
            add(systemMsg)
            synchronized(memoryHistory) {
                addAll(memoryHistory.takeLast(6))
            }
            add(EdeathGroqMsg(role = "user", content = prompt))
        }

        for (modelId in modelCandidates) {
            val answer = runCatching {
                val req = EdeathGroqReq(model = modelId, messages = conversation)
                val resp = httpClient.post("https://api.groq.com/openai/v1/chat/completions") {
                    header("Authorization", "Bearer $apiKey")
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(req))
                }
                if (!resp.status.isSuccess()) return@runCatching null
                val parsed = json.decodeFromString<EdeathGroqResp>(resp.bodyAsText())
                parsed.choices.firstOrNull()?.message?.content
                    ?.replace("**", "")
                    ?.replace("*", "")
                    ?.replace("#", "")
                    ?.replace("`", "")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            }.getOrNull()

            if (answer != null) {
                synchronized(memoryHistory) {
                    memoryHistory.add(EdeathGroqMsg(role = "user", content = prompt))
                    memoryHistory.add(EdeathGroqMsg(role = "assistant", content = answer))
                    while (memoryHistory.size > 8) memoryHistory.removeAt(0)
                }
                return answer
            }
        }
        return "Sorry, I could not get an answer right now. Please check your internet connection."
    }
}
