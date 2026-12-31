package com.rns.balancemaintainer.edeath

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Provides hands-free Android device control (Quick Settings tiles, navigation,
 * and messaging send buttons) when enabled by the user in Accessibility Settings.
 */
class EdeathAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString().orEmpty()

        if (pendingSendAndPin && (pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b")) {
            if (System.currentTimeMillis() > pendingSendAndPinExpiresAt) {
                pendingSendAndPin = false
            } else if (findAndClickByTextOrDesc(root, "Send")) {
                pendingSendAndPin = false
                handler.postDelayed({ attemptPinLastWhatsAppMessage() }, 750L)
                return
            }
        }

        val label = pendingClickLabel ?: return
        if (System.currentTimeMillis() > pendingClickExpiresAt) {
            pendingClickLabel = null
            return
        }
        if (findAndClickByTextOrDesc(root, label)) {
            pendingClickLabel = null
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun toggleQuickSettingsTile(tileKeywords: List<String>, onResult: (Boolean) -> Unit) {
        val opened = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        if (!opened) {
            onResult(false)
            return
        }
        handler.postDelayed({
            val root = rootInActiveWindow
            var clicked = false
            if (root != null) {
                for (keyword in tileKeywords) {
                    if (findAndClickByTextOrDesc(root, keyword)) {
                        clicked = true
                        break
                    }
                }
            }
            if (clicked) {
                handler.postDelayed({
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }, 350L)
            }
            onResult(clicked)
        }, 650L)
    }

    fun scheduleAutoTap(buttonLabel: String, timeoutMs: Long = 5000L) {
        pendingClickLabel = buttonLabel
        pendingClickExpiresAt = System.currentTimeMillis() + timeoutMs
    }

    fun scheduleAutoSendAndPin(timeoutMs: Long = 7000L) {
        pendingSendAndPin = true
        pendingSendAndPinExpiresAt = System.currentTimeMillis() + timeoutMs
    }

    private fun attemptPinLastWhatsAppMessage() {
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

        val lastMsg = findLastLongClickableMessage(root) ?: return
        if (!lastMsg.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) return

        handler.postDelayed({
            val menuRoot = rootInActiveWindow ?: return@postDelayed
            if (findAndClickByTextOrDesc(menuRoot, "Pin")) {
                handler.postDelayed({
                    val pinDialogRoot = rootInActiveWindow ?: return@postDelayed
                    findAndClickByTextOrDesc(pinDialogRoot, "30 days")
                    handler.postDelayed({
                        val confirmRoot = rootInActiveWindow ?: return@postDelayed
                        findAndClickByTextOrDesc(confirmRoot, "Pin")
                    }, 300L)
                }, 450L)
            }
        }, 450L)
    }

    private fun findLastLongClickableMessage(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var lastFound: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo) {
            if (!n.isPassword && n.isLongClickable && !n.text.isNullOrBlank()) {
                lastFound = n
            }
            for (i in 0 until n.childCount) {
                val child = n.getChild(i) ?: continue
                walk(child)
            }
        }
        walk(node)
        return lastFound
    }

    fun performSystemAction(action: Int): Boolean {
        return performGlobalAction(action)
    }

    fun lockPhone(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    fun takeScreenshotAction(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        } else {
            false
        }
    }

    private fun findAndClickByTextOrDesc(node: AccessibilityNodeInfo, keyword: String): Boolean {
        val text = node.text?.toString()?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        val target = keyword.lowercase()

        // Never click on password/PIN entry fields
        if (node.isPassword) return false

        if (text.contains(target) || desc.contains(target)) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable) {
                    return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                current = current.parent
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findAndClickByTextOrDesc(child, keyword)) {
                return true
            }
        }
        return false
    }

    companion object {
        @Volatile
        var instance: EdeathAccessibilityService? = null
            private set

        @Volatile
        private var pendingClickLabel: String? = null

        @Volatile
        private var pendingClickExpiresAt: Long = 0L

        @Volatile
        private var pendingSendAndPin: Boolean = false

        @Volatile
        private var pendingSendAndPinExpiresAt: Long = 0L

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            return enabled.contains(EdeathAccessibilityService::class.java.simpleName)
        }
    }
}
