package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

private const val TAG = "RootxAccessibility"
private const val WHATSAPP_PKG = "com.whatsapp"
private const val WHATSAPP_BIZ_PKG = "com.whatsapp.w4b"
private const val YOUTUBE_PKG = "com.google.android.youtube"

/**
 * Strictly flag-gated AccessibilityService for:
 * 1. Pressing WhatsApp / WA Business Send button (10s flag TTL after whatsapp_message tool runs)
 * 2. Playing the first REAL non-Ad, non-Shorts video in YouTube search results (15s flag TTL, 500ms retry)
 *
 * Without an active armed flag, this service NEVER clicks or modifies any screen.
 */
class RootxAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var youtubePollRunnable: Runnable? = null
    private var waMediaPollRunnable: Runnable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d(TAG, "RootxAccessibilityService connected.")
    }

    override fun onDestroy() {
        stopYouTubePolling()
        stopWaMediaPolling()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() {
        stopYouTubePolling()
        stopWaMediaPolling()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        val now = System.currentTimeMillis()

        // 1A. WhatsApp auto-Send MEDIA/FILE (strictly armed inside 18s window; handles picker + preview)
        if ((pkg == WHATSAPP_PKG || pkg == WHATSAPP_BIZ_PKG) && now <= pendingWaMediaUntilMs) {
            ensureWaMediaPolling()
            stepWhatsAppMediaSend(pkg)
            return
        }

        // 1B. WhatsApp auto-Send TEXT ONLY when armed inside 10s window
        if ((pkg == WHATSAPP_PKG || pkg == WHATSAPP_BIZ_PKG) && now <= pendingWhatsAppSendUntilMs) {
            val root = rootInActiveWindow ?: return
            if (tryClickWhatsAppSend(root, pkg)) {
                val cb = pendingWhatsAppDeferred
                clearWhatsAppFlag()
                cb?.complete(true)
            }
            return
        }

        // 2. YouTube auto-play first real video ONLY when armed inside 15s window
        if (pkg == YOUTUBE_PKG && now <= pendingYouTubePlayUntilMs) {
            ensureYouTubePolling()
            tryClickFirstRealYouTubeVideo()
        }
    }

    private fun ensureWaMediaPolling() {
        if (waMediaPollRunnable != null) return
        val runnable = object : Runnable {
            override fun run() {
                if (System.currentTimeMillis() > pendingWaMediaUntilMs) {
                    val cb = pendingWaMediaDeferred
                    clearWhatsAppMediaFlag()
                    cb?.complete(false)
                    stopWaMediaPolling()
                    return
                }
                val activePkg = rootInActiveWindow?.packageName?.toString().orEmpty()
                if (activePkg == WHATSAPP_PKG || activePkg == WHATSAPP_BIZ_PKG) {
                    if (stepWhatsAppMediaSend(activePkg)) {
                        stopWaMediaPolling()
                        return
                    }
                }
                handler.postDelayed(this, 420L)
            }
        }
        waMediaPollRunnable = runnable
        handler.postDelayed(runnable, 380L)
    }

    private fun stopWaMediaPolling() {
        waMediaPollRunnable?.let { handler.removeCallbacks(it) }
        waMediaPollRunnable = null
    }

    /**
     * Drives WhatsApp / WA Business media share flow strictly under an active 18s flag:
     * - Case A (direct JID or after picker): caption/preview screen is showing -> click Send immediately!
     * - Case B (contact picker shown): search/tap matching contact name row, then tap Send/Next FAB.
     */
    private fun stepWhatsAppMediaSend(pkg: String): Boolean {
        val now = System.currentTimeMillis()
        if (now - waMediaLastActionMs < 480L) return false
        val root = rootInActiveWindow ?: return false

        // Identify whether we are on the caption/media preview screen vs the "Send to..." contact picker
        val hasCaptionInput = hasAnyViewId(
            root,
            listOf("$pkg:id/caption", "com.whatsapp:id/caption", "com.whatsapp.w4b:id/caption")
        )
        val hasPickerTitle = containsAnyVisibleText(root, setOf("send to…", "send to...", "send to", "forward to", "शेयर करें", "भेजें"))
        val hasSearchSrc = hasAnyViewId(
            root,
            listOf("$pkg:id/search_src_text", "com.whatsapp:id/search_src_text", "com.whatsapp.w4b:id/search_src_text")
        )
        val isContactPicker = !hasCaptionInput && (hasPickerTitle || hasSearchSrc)

        // Case 1: Final caption/media preview screen (or direct JID screen) -> click Send & finish!
        if (!isContactPicker && (hasCaptionInput || waMediaContactSelected)) {
            if (tryClickWhatsAppSend(root, pkg)) {
                waMediaLastActionMs = now
                Log.d(TAG, "Auto-clicked final WhatsApp media Send button")
                val cb = pendingWaMediaDeferred
                clearWhatsAppMediaFlag()
                cb?.complete(true)
                return true
            }
            return false
        }

        // Case 2: Contact picker after contact is already selected -> tap Next/Forward/Send arrow once
        if (isContactPicker && waMediaContactSelected && !waMediaClickedPickerNext) {
            if (tryClickWhatsAppPickerForward(root, pkg)) {
                waMediaClickedPickerNext = true
                waMediaLastActionMs = now
                Log.d(TAG, "Auto-clicked WhatsApp picker forward/send arrow")
                return false
            }
        }

        // Still on contact picker -> try to select the exact target contact first
        val target = waMediaTargetContact.trim()
        if (isContactPicker && target.isNotBlank() && !waMediaContactSelected) {
            val clickedContact = findAndClickContactRow(root, target)
            if (clickedContact) {
                waMediaLastActionMs = now
                waMediaContactSelected = true
                Log.d(TAG, "Auto-selected contact row in WA picker: $target")
                return false
            }

            // If search box is visible and we haven't typed the target name yet, filter the picker!
            if (hasSearchSrc && !waMediaTypedQuery) {
                val searchBox = findFirstViewByIds(
                    root,
                    listOf("$pkg:id/search_src_text", "com.whatsapp:id/search_src_text", "com.whatsapp.w4b:id/search_src_text")
                )
                if (searchBox != null) {
                    val args = android.os.Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, target)
                    }
                    if (searchBox.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                        waMediaTypedQuery = true
                        waMediaLastActionMs = now
                        Log.d(TAG, "Typed contact filter in WA picker: $target")
                        return false
                    }
                }
            }

            // If search icon button exists and search bar isn't open yet, tap search icon
            if (!hasSearchSrc && !waMediaClickedSearch) {
                val searchBtn = findFirstViewByIds(
                    root,
                    listOf("$pkg:id/menuitem_search", "com.whatsapp:id/menuitem_search", "com.whatsapp.w4b:id/menuitem_search")
                )
                if (searchBtn != null && clickSelfOrParent(searchBtn)) {
                    waMediaClickedSearch = true
                    waMediaLastActionMs = now
                    Log.d(TAG, "Opened search inside WA picker")
                    return false
                }
            }
        }

        return false
    }

    private fun findAndClickContactRow(root: AccessibilityNodeInfo, targetName: String): Boolean {
        val targetLower = targetName.lowercase(Locale.ENGLISH)
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        collectTextMatches(root, targetLower, candidates)
        // Prefer exact match outside EditText search box
        val filtered = candidates.filterNot { node ->
            node.className?.toString()?.contains("EditText", ignoreCase = true) == true
        }
        val exact = filtered.firstOrNull {
            it.text?.toString()?.trim()?.equals(targetName, ignoreCase = true) == true
        }
        val chosen = exact ?: filtered.firstOrNull() ?: return false
        return clickSelfOrParent(chosen)
    }

    private fun collectTextMatches(
        node: AccessibilityNodeInfo?,
        queryLower: String,
        out: MutableList<AccessibilityNodeInfo>
    ) {
        if (node == null) return
        val txt = node.text?.toString()?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
        if (txt.isNotBlank() && (txt == queryLower || txt.contains(queryLower))) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            collectTextMatches(node.getChild(i), queryLower, out)
        }
    }

    private fun hasAnyViewId(root: AccessibilityNodeInfo, ids: List<String>): Boolean =
        ids.any { id -> !root.findAccessibilityNodeInfosByViewId(id).isNullOrEmpty() }

    private fun findFirstViewByIds(root: AccessibilityNodeInfo, ids: List<String>): AccessibilityNodeInfo? {
        for (id in ids) {
            val found = root.findAccessibilityNodeInfosByViewId(id)?.firstOrNull()
            if (found != null) return found
        }
        return null
    }

    private fun containsAnyVisibleText(node: AccessibilityNodeInfo?, targets: Set<String>): Boolean {
        if (node == null) return false
        val txt = node.text?.toString()?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
        if (txt.isNotBlank() && targets.any { txt.startsWith(it) }) return true
        for (i in 0 until node.childCount) {
            if (containsAnyVisibleText(node.getChild(i), targets)) return true
        }
        return false
    }

    private fun tryClickWhatsAppSend(root: AccessibilityNodeInfo, pkg: String): Boolean {
        val targetIds = listOf("$pkg:id/send", "com.whatsapp:id/send", "com.whatsapp.w4b:id/send")
        for (id in targetIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id)
            if (!nodes.isNullOrEmpty()) {
                for (node in nodes) {
                    if (clickSelfOrParent(node)) {
                        Log.d(TAG, "Clicked WhatsApp send button via viewId=$id")
                        return true
                    }
                }
            }
        }
        // Fallback: contentDescription == Send
        return findAndClickByDescription(root, setOf("send", "भेजें"))
    }

    private fun tryClickWhatsAppPickerForward(root: AccessibilityNodeInfo, pkg: String): Boolean {
        if (tryClickWhatsAppSend(root, pkg)) return true
        return findAndClickByDescription(root, setOf("next", "forward", "आगे"))
    }

    private fun findAndClickByDescription(node: AccessibilityNodeInfo?, labels: Set<String>): Boolean {
        if (node == null) return false
        val desc = node.contentDescription?.toString()?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
        val text = node.text?.toString()?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
        if (desc in labels || text in labels) {
            if (clickSelfOrParent(node)) return true
        }
        for (i in 0 until node.childCount) {
            if (findAndClickByDescription(node.getChild(i), labels)) return true
        }
        return false
    }

    private fun ensureYouTubePolling() {
        if (youtubePollRunnable != null) return
        val runnable = object : Runnable {
            override fun run() {
                if (System.currentTimeMillis() > pendingYouTubePlayUntilMs) {
                    val cb = pendingYouTubeDeferred
                    clearYouTubeFlag()
                    cb?.complete(null)
                    stopYouTubePolling()
                    return
                }
                val clicked = tryClickFirstRealYouTubeVideo()
                if (clicked) {
                    stopYouTubePolling()
                } else {
                    handler.postDelayed(this, 500L)
                }
            }
        }
        youtubePollRunnable = runnable
        handler.postDelayed(runnable, 500L)
    }

    private fun stopYouTubePolling() {
        youtubePollRunnable?.let { handler.removeCallbacks(it) }
        youtubePollRunnable = null
    }

    private fun tryClickFirstRealYouTubeVideo(): Boolean {
        val root = rootInActiveWindow ?: return false
        val candidate = findFirstRealVideoNode(root) ?: return false
        val title = extractCleanVideoTitle(candidate)
        if (clickSelfOrParent(candidate)) {
            val cb = pendingYouTubeDeferred
            clearYouTubeFlag()
            cb?.complete(title)
            Log.d(TAG, "Clicked YouTube real video: $title")
            return true
        }
        return false
    }

    private fun findFirstRealVideoNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        val desc = node.contentDescription?.toString().orEmpty()
        val descLower = desc.lowercase(Locale.ENGLISH)
        val txtLower = node.text?.toString().orEmpty().lowercase(Locale.ENGLISH)
        val combined = "$descLower $txtLower"

        // Strictly skip Ads, Sponsored, Promoted, and Shorts rows
        val isAdOrShort = descLower.contains("sponsored") ||
            descLower.contains("promoted") ||
            Regex("""\bad\b""").containsMatchIn(combined) ||
            combined.contains("youtube shorts") ||
            combined.contains("shorts")

        if (!isAdOrShort && node.isClickable && isLikelyRealVideo(descLower)) {
            return node
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFirstRealVideoNode(child)
            if (found != null) return found
        }
        return null
    }

    private fun isLikelyRealVideo(descLower: String): Boolean {
        if (descLower.length < 18) return false
        val hasViews = descLower.contains("view") || descLower.contains("दृश्य") || descLower.contains("watching")
        val hasDuration = descLower.contains("minute") || descLower.contains("second") ||
            descLower.contains("hour") || Regex("""\b\d+:\d{2}\b""").containsMatchIn(descLower)
        return hasViews && hasDuration
    }

    private fun extractCleanVideoTitle(node: AccessibilityNodeInfo): String {
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (desc.isNotBlank()) {
            return desc.substringBefore(" - ").substringBefore(",").take(68).trim().ifBlank { "YouTube Video" }
        }
        return node.text?.toString()?.trim()?.take(68).orEmpty().ifBlank { "YouTube Video" }
    }

    private fun clickSelfOrParent(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 5) {
            if (cur.isClickable && cur.isEnabled) {
                return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            cur = cur.parent
            depth++
        }
        return false
    }

    companion object {
        @Volatile
        private var instance: RootxAccessibilityService? = null

        @Volatile
        private var pendingWhatsAppSendUntilMs: Long = 0L

        @Volatile
        private var pendingWhatsAppDeferred: CompletableDeferred<Boolean>? = null

        @Volatile
        private var pendingWaMediaUntilMs: Long = 0L

        @Volatile
        private var pendingWaMediaDeferred: CompletableDeferred<Boolean>? = null

        @Volatile
        private var waMediaTargetContact: String = ""

        @Volatile
        private var waMediaContactSelected: Boolean = false

        @Volatile
        private var waMediaClickedPickerNext: Boolean = false

        @Volatile
        private var waMediaClickedSearch: Boolean = false

        @Volatile
        private var waMediaTypedQuery: Boolean = false

        @Volatile
        private var waMediaLastActionMs: Long = 0L

        @Volatile
        private var pendingYouTubePlayUntilMs: Long = 0L

        @Volatile
        private var pendingYouTubeDeferred: CompletableDeferred<String?>? = null

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val target = "${context.packageName}/${RootxAccessibilityService::class.java.name}"
            val shortTarget = "${context.packageName}/.service.RootxAccessibilityService"
            return enabled.split(":").any {
                it.equals(target, ignoreCase = true) || it.equals(shortTarget, ignoreCase = true)
            }
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }

        fun armWhatsAppSend(): CompletableDeferred<Boolean> {
            pendingWhatsAppDeferred?.complete(false)
            val deferred = CompletableDeferred<Boolean>()
            pendingWhatsAppDeferred = deferred
            pendingWhatsAppSendUntilMs = System.currentTimeMillis() + 10_000L
            return deferred
        }

        fun clearWhatsAppFlag() {
            pendingWhatsAppSendUntilMs = 0L
            pendingWhatsAppDeferred = null
        }

        /**
         * Arms automatic WhatsApp / WA Business media (image / PDF / code file) sending.
         * If directJidUsed = true, WhatsApp opens straight onto the preview screen with Send visible.
         * Otherwise the service searches & picks targetContactName inside the picker, then clicks Send.
         */
        fun armWhatsAppMediaSend(
            targetContactName: String,
            directJidUsed: Boolean,
            timeoutMs: Long = 18_000L
        ): CompletableDeferred<Boolean> {
            pendingWaMediaDeferred?.complete(false)
            val deferred = CompletableDeferred<Boolean>()
            waMediaTargetContact = targetContactName
            waMediaContactSelected = directJidUsed
            waMediaClickedPickerNext = false
            waMediaClickedSearch = false
            waMediaTypedQuery = false
            waMediaLastActionMs = 0L
            pendingWaMediaDeferred = deferred
            pendingWaMediaUntilMs = System.currentTimeMillis() + timeoutMs
            instance?.ensureWaMediaPolling()
            return deferred
        }

        fun clearWhatsAppMediaFlag() {
            pendingWaMediaUntilMs = 0L
            pendingWaMediaDeferred = null
            waMediaTargetContact = ""
            waMediaContactSelected = false
            waMediaClickedPickerNext = false
            waMediaClickedSearch = false
            waMediaTypedQuery = false
            waMediaLastActionMs = 0L
        }

        fun armYouTubeAutoPlay(): CompletableDeferred<String?> {
            pendingYouTubeDeferred?.complete(null)
            val deferred = CompletableDeferred<String?>()
            pendingYouTubeDeferred = deferred
            pendingYouTubePlayUntilMs = System.currentTimeMillis() + 15_000L
            instance?.ensureYouTubePolling()
            return deferred
        }

        fun clearYouTubeFlag() {
            pendingYouTubePlayUntilMs = 0L
            pendingYouTubeDeferred = null
        }

        suspend fun awaitWhatsAppSend(deferred: CompletableDeferred<Boolean>): Boolean =
            withTimeoutOrNull(10_000L) { deferred.await() } ?: false.also { clearWhatsAppFlag() }

        suspend fun awaitWhatsAppMediaSend(
            deferred: CompletableDeferred<Boolean>,
            timeoutMs: Long = 18_000L
        ): Boolean =
            withTimeoutOrNull(timeoutMs) { deferred.await() } ?: false.also { clearWhatsAppMediaFlag() }

        suspend fun awaitYouTubeAutoPlay(deferred: CompletableDeferred<String?>): String? =
            withTimeoutOrNull(15_000L) { deferred.await() }.also { if (it == null) clearYouTubeFlag() }
    }
}
