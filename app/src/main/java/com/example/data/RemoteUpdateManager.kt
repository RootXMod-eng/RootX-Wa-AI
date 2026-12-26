package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.BuildConfig
import com.example.ai.WebMediaFinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MAX_MANIFEST_BYTES = 256 * 1024 // 256 KB strict safety cap

const val DEFAULT_GITHUB_REPO_OWNER = "RootXMod-eng"
const val DEFAULT_GITHUB_REPO_NAME = "RootX-Wa-AI"
const val DEFAULT_GITHUB_REPO_SLUG = "$DEFAULT_GITHUB_REPO_OWNER/$DEFAULT_GITHUB_REPO_NAME"
const val DEFAULT_GITHUB_REPO_URL = "https://github.com/$DEFAULT_GITHUB_REPO_SLUG"
const val DEFAULT_GITHUB_RELEASES_URL = "$DEFAULT_GITHUB_REPO_URL/releases/latest"
const val DEFAULT_GITHUB_RAW_MANIFEST_URL =
    "https://raw.githubusercontent.com/$DEFAULT_GITHUB_REPO_SLUG/main/rootx_update.json"
const val DEFAULT_GITHUB_API_LATEST_RELEASE_URL =
    "https://api.github.com/repos/$DEFAULT_GITHUB_REPO_SLUG/releases/latest"

/**
 * Parsed Remote OTA Update Manifest fetched over HTTPS JSON and/or GitHub Releases API.
 *
 * Strictly safe & Google Play Policy compliant:
 * - Updates AI instructions, keyword auto-rules, extra skip keywords, recommended model & live banner.
 * - Checks whether a newer app release exists via latestAppVersionCode > BuildConfig.VERSION_CODE
 *   OR GitHub Release tag > BuildConfig.VERSION_NAME, and opens the HTTPS release page in the browser
 *   (never downloads/executes .dex/.jar/.so/.apk).
 * - Never modifies locked identity (ROOTX WA AI / RootXMod team / PRANAV PATEL).
 */
data class RemoteUpdateManifest(
    val configVersion: Int,
    val configVersionName: String,
    val changelog: String,
    val promptRules: String,
    val announcement: String,
    val extraIgnoredKeywords: String,
    val recommendedModel: String?,
    val autoRules: List<AutoRule>,
    val latestAppVersionCode: Int,
    val latestAppVersionName: String,
    val appReleaseUrl: String?,
    val sourceLabel: String = "GitHub",
    val fetchedAtMs: Long = System.currentTimeMillis()
) {
    fun hasNewerOtaConfig(installedConfigVersion: Int): Boolean =
        configVersion > installedConfigVersion

    fun hasNewerAppRelease(
        installedVersionCode: Int = BuildConfig.VERSION_CODE,
        installedVersionName: String = BuildConfig.VERSION_NAME
    ): Boolean {
        if (appReleaseUrl.isNullOrBlank()) return false
        if (latestAppVersionCode > installedVersionCode) return true
        return RemoteUpdateManager.compareVersionNames(latestAppVersionName, installedVersionName) > 0
    }
}

data class RemoteUpdateUiState(
    val isChecking: Boolean = false,
    val availableManifest: RemoteUpdateManifest? = null,
    val hasOtaUpdate: Boolean = false,
    val hasAppReleaseUpdate: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val latencyMs: Long? = null,
    val repoSlug: String = DEFAULT_GITHUB_REPO_SLUG
)

private data class GitHubTarget(
    val manifestUrls: List<String>,
    val releaseApiUrl: String?,
    val releasePageFallbackUrl: String?,
    val repoSlug: String?
)

private data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val htmlUrl: String
)

object RemoteUpdateManager {

    private val ALLOWED_RECOMMENDED_MODELS = setOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite"
    )

    private val GITHUB_REPO_REGEX = Regex(
        "^https://github\\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)(?:/.*)?$"
    )
    private val GITHUB_RAW_REGEX = Regex(
        "^https://raw\\.githubusercontent\\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)/([^/]+)/(.+)$"
    )

    /**
     * Strict HTTPS-only validator for manifest URLs and release page URLs.
     */
    fun validateHttpsUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            if (scheme == "https" && !uri.host.isNullOrBlank()) {
                trimmed
            } else {
                null
            }
        }.getOrNull()
    }

    /**
     * Resolves a GitHub repo URL, raw GitHub JSON URL, or any custom HTTPS JSON URL
     * into ordered manifest candidates plus optional GitHub Releases API endpoint.
     */
    private fun resolveTarget(rawInput: String): GitHubTarget? {
        val clean = validateHttpsUrl(rawInput.ifBlank { DEFAULT_GITHUB_RAW_MANIFEST_URL })
            ?: return null

        val repoMatch = GITHUB_REPO_REGEX.matchEntire(clean)
        if (repoMatch != null) {
            val owner = repoMatch.groupValues[1]
            val repo = repoMatch.groupValues[2].removeSuffix(".git")
            val slug = "$owner/$repo"
            return GitHubTarget(
                manifestUrls = listOf(
                    "https://raw.githubusercontent.com/$slug/main/rootx_update.json",
                    "https://raw.githubusercontent.com/$slug/master/rootx_update.json"
                ),
                releaseApiUrl = "https://api.github.com/repos/$slug/releases/latest",
                releasePageFallbackUrl = "https://github.com/$slug/releases/latest",
                repoSlug = slug
            )
        }

        val rawMatch = GITHUB_RAW_REGEX.matchEntire(clean)
        if (rawMatch != null) {
            val owner = rawMatch.groupValues[1]
            val repo = rawMatch.groupValues[2]
            val branch = rawMatch.groupValues[3]
            val path = rawMatch.groupValues[4]
            val slug = "$owner/$repo"
            val altBranch = if (branch == "main") "master" else "main"
            return GitHubTarget(
                manifestUrls = listOf(
                    clean,
                    "https://raw.githubusercontent.com/$slug/$altBranch/$path"
                ).distinct(),
                releaseApiUrl = "https://api.github.com/repos/$slug/releases/latest",
                releasePageFallbackUrl = "https://github.com/$slug/releases/latest",
                repoSlug = slug
            )
        }

        return GitHubTarget(
            manifestUrls = listOf(clean),
            releaseApiUrl = null,
            releasePageFallbackUrl = null,
            repoSlug = null
        )
    }

    fun extractRepoSlug(rawUrl: String): String {
        val clean = rawUrl.trim().ifBlank { DEFAULT_GITHUB_RAW_MANIFEST_URL }
        return resolveTarget(clean)?.repoSlug ?: DEFAULT_GITHUB_REPO_SLUG
    }

    /**
     * Checks both GitHub raw `rootx_update.json` (main/master) AND GitHub Releases API
     * so updates work whether pushed via OTA JSON or a published GitHub Release!
     */
    suspend fun checkGitHubUpdates(rawUrl: String): Result<Pair<RemoteUpdateManifest, Long>> =
        withContext(Dispatchers.IO) {
            val target = resolveTarget(rawUrl)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Sirf valid HTTPS GitHub repo ya JSON URL daalein.")
                )

            val startMs = System.currentTimeMillis()
            var manifest: RemoteUpdateManifest? = null
            var lastManifestError: Throwable? = null
            var gotNotFoundOnly = true

            for (url in target.manifestUrls) {
                val res = fetchSingleManifest(url)
                if (res.isSuccess) {
                    manifest = res.getOrNull()
                    gotNotFoundOnly = false
                    break
                } else {
                    val err = res.exceptionOrNull()
                    lastManifestError = err
                    if (err !is ManifestNotFoundException) {
                        gotNotFoundOnly = false
                    }
                }
            }

            // Also check GitHub Releases API (gracefully skipped if repo has no releases yet)
            val releaseInfo = target.releaseApiUrl?.let { fetchLatestGitHubRelease(it) }
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

            if (manifest != null) {
                val merged = mergeWithGitHubRelease(manifest, releaseInfo, target)
                return@withContext Result.success(merged to latency)
            }

            if (releaseInfo != null) {
                val releaseOnly = RemoteUpdateManifest(
                    configVersion = 0,
                    configVersionName = "Built-in",
                    changelog = releaseInfo.notes.ifBlank { releaseInfo.title },
                    promptRules = "",
                    announcement = "",
                    extraIgnoredKeywords = "",
                    recommendedModel = null,
                    autoRules = emptyList(),
                    latestAppVersionCode = BuildConfig.VERSION_CODE,
                    latestAppVersionName = normalizeVersionName(releaseInfo.tagName),
                    appReleaseUrl = releaseInfo.htmlUrl,
                    sourceLabel = "GitHub Release (${target.repoSlug ?: DEFAULT_GITHUB_REPO_SLUG})"
                )
                return@withContext Result.success(releaseOnly to latency)
            }

            if (gotNotFoundOnly && target.repoSlug != null) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "GitHub repo (${target.repoSlug}) connected hai — par abhi rootx_update.json ya Release push nahi hua hai."
                    )
                )
            }

            Result.failure(
                lastManifestError ?: IllegalStateException("GitHub update server se connect nahi hua.")
            )
        }

    private fun mergeWithGitHubRelease(
        base: RemoteUpdateManifest,
        release: GitHubReleaseInfo?,
        target: GitHubTarget
    ): RemoteUpdateManifest {
        val releaseVer = release?.tagName?.let { normalizeVersionName(it) }.orEmpty()
        val releaseIsNewer = release != null &&
            compareVersionNames(releaseVer, base.latestAppVersionName) > 0

        val finalVersionName = if (releaseIsNewer) releaseVer else base.latestAppVersionName
        val finalReleaseUrl = when {
            releaseIsNewer && !release?.htmlUrl.isNullOrBlank() -> release?.htmlUrl
            !base.appReleaseUrl.isNullOrBlank() -> base.appReleaseUrl
            !release?.htmlUrl.isNullOrBlank() -> release?.htmlUrl
            else -> target.releasePageFallbackUrl
        }
        val finalChangelog = buildString {
            if (base.changelog.isNotBlank()) append(base.changelog)
            if (releaseIsNewer && release != null && release.notes.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                append("Release ${release.tagName}:\n${release.notes}")
            }
        }
        return base.copy(
            changelog = finalChangelog.take(1800),
            latestAppVersionName = finalVersionName,
            appReleaseUrl = finalReleaseUrl,
            sourceLabel = if (target.repoSlug != null) "GitHub (${target.repoSlug})" else "Remote HTTPS"
        )
    }

    private class ManifestNotFoundException(message: String) : Exception(message)

    private fun fetchSingleManifest(safeUrl: String): Result<RemoteUpdateManifest> = runCatching {
        val cacheBuster = if ("?" in safeUrl) "&" else "?"
        val request = Request.Builder()
            .url("${safeUrl}${cacheBuster}t=${System.currentTimeMillis() / 30_000L}")
            .header("Accept", "application/json, text/plain, */*")
            .header("Cache-Control", "no-cache")
            .header("Pragma", "no-cache")
            .header("User-Agent", "ROOTX-WA-AI/${BuildConfig.VERSION_NAME}")
            .build()

        WebMediaFinder.mediaHttpClient.newCall(request).execute().use { response ->
            if (response.code == 404) {
                throw ManifestNotFoundException("rootx_update.json not found (404)")
            }
            if (!response.isSuccessful) {
                error("Server error HTTP ${response.code}")
            }
            val body = response.body ?: error("Empty response from update server")
            val text = readBoundedUtf8(body.byteStream())
            if (text.isEmpty() || !text.startsWith("{")) {
                error("Invalid JSON format — '{' se shuru hona chahiye")
            }
            parseManifestJson(text)
        }
    }

    private fun fetchLatestGitHubRelease(apiUrl: String): GitHubReleaseInfo? = runCatching {
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "ROOTX-WA-AI/${BuildConfig.VERSION_NAME}")
            .build()

        WebMediaFinder.mediaHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body ?: return@use null
            val text = readBoundedUtf8(body.byteStream())
            val obj = JSONObject(text)
            val tag = obj.optString("tag_name").trim().take(32)
            val htmlUrl = validateHttpsUrl(obj.optString("html_url")) ?: return@use null
            if (tag.isEmpty()) return@use null
            GitHubReleaseInfo(
                tagName = tag,
                title = obj.optString("name").trim().take(120),
                notes = obj.optString("body").trim().take(1200),
                htmlUrl = htmlUrl
            )
        }
    }.getOrNull()

    private fun readBoundedUtf8(input: java.io.InputStream): String {
        val bytes = input.use { stream ->
            val buffer = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_MANIFEST_BYTES) {
                    error("Update JSON bahut bada hai (>256 KB)")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
        return bytes.toString(Charsets.UTF_8).trim()
    }

    fun normalizeVersionName(raw: String): String =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .trim()
            .ifBlank { BuildConfig.VERSION_NAME }

    fun compareVersionNames(candidate: String, current: String): Int {
        val aParts = normalizeVersionName(candidate).split(Regex("[^0-9]+")).filter { it.isNotEmpty() }
            .mapNotNull { it.toIntOrNull() }
        val bParts = normalizeVersionName(current).split(Regex("[^0-9]+")).filter { it.isNotEmpty() }
            .mapNotNull { it.toIntOrNull() }
        if (aParts.isEmpty() || bParts.isEmpty()) return 0
        val maxLen = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxLen) {
            val av = aParts.getOrElse(i) { 0 }
            val bv = bParts.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun parseManifestJson(rawJson: String): RemoteUpdateManifest {
        val root = JSONObject(rawJson)

        val configVersion = root.optInt("configVersion", 0).coerceAtLeast(0)
        val configVersionName = root.optString("configVersionName", "OTA-$configVersion.0")
            .trim()
            .take(32)
            .ifBlank { "OTA-$configVersion.0" }
        val changelog = root.optString("changelog", "")
            .trim()
            .take(1500)
        val promptRules = root.optString("promptRules", "")
            .trim()
            .take(4000)
        val announcement = root.optString("announcement", "")
            .trim()
            .take(320)
        val extraIgnoredKeywords = root.optString("extraIgnoredKeywords", "")
            .trim()
            .take(400)

        val rawModel = root.optString("recommendedModel", "").trim()
        val recommendedModel = rawModel.takeIf { it in ALLOWED_RECOMMENDED_MODELS }

        val rulesList = mutableListOf<AutoRule>()
        val rulesArr: JSONArray? = root.optJSONArray("autoRules")
        if (rulesArr != null) {
            val maxRules = rulesArr.length().coerceAtMost(30)
            for (i in 0 until maxRules) {
                val obj = rulesArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(60)
                val triggers = obj.optString("triggers").trim().take(200)
                val reply = obj.optString("reply").trim().take(600)
                val enabled = obj.optBoolean("enabled", true)
                if (triggers.isNotBlank() && reply.isNotBlank()) {
                    // Negative IDs prevent collisions with user local rules
                    rulesList.add(
                        AutoRule(
                            id = -(1000L + i),
                            title = title.ifBlank { triggers.substringBefore(",").trim() },
                            triggersCsv = triggers,
                            replyText = reply,
                            enabled = enabled
                        )
                    )
                }
            }
        }

        val latestAppVersionCode = root.optInt("latestAppVersionCode", BuildConfig.VERSION_CODE)
            .coerceAtLeast(0)
        val latestAppVersionName = root.optString("latestAppVersionName", BuildConfig.VERSION_NAME)
            .trim()
            .take(24)
        val appReleaseUrl = validateHttpsUrl(root.optString("appReleaseUrl", ""))
            ?: DEFAULT_GITHUB_RELEASES_URL

        return RemoteUpdateManifest(
            configVersion = configVersion,
            configVersionName = configVersionName,
            changelog = changelog,
            promptRules = promptRules,
            announcement = announcement,
            extraIgnoredKeywords = extraIgnoredKeywords,
            recommendedModel = recommendedModel,
            autoRules = rulesList,
            latestAppVersionCode = latestAppVersionCode,
            latestAppVersionName = latestAppVersionName,
            appReleaseUrl = appReleaseUrl,
            sourceLabel = "GitHub ($DEFAULT_GITHUB_REPO_SLUG)"
        )
    }

    /**
     * Generates a ready-to-commit `rootx_update.json` template pre-wired to RootXMod-eng/RootX-Wa-AI.
     */
    fun buildSampleManifestJson(currentConfigVersion: Int = 1): String {
        val nextVer = (currentConfigVersion + 1).coerceAtLeast(1)
        val obj = JSONObject()
            .put("configVersion", nextVer)
            .put("configVersionName", "OTA-$nextVer.0")
            .put("changelog", "New smart replies, updated business rules, and faster Hindi/Hinglish tuning.")
            .put("announcement", "New OTA update live from GitHub! No APK reinstall needed.")
            .put("promptRules", "Replies hamesha short, polite aur natural Hinglish mein do.")
            .put("extraIgnoredKeywords", "bank alert, debit alert, credit alert")
            .put("recommendedModel", "gemini-3.5-flash-lite")
            .put(
                "autoRules",
                JSONArray().put(
                    JSONObject()
                        .put("title", "Remote Timing")
                        .put("triggers", "timing, open time, kab khulta")
                        .put("reply", "Hum roz subah 10 AM se raat 8 PM tak available hain!")
                        .put("enabled", true)
                )
            )
            .put("latestAppVersionCode", BuildConfig.VERSION_CODE)
            .put("latestAppVersionName", BuildConfig.VERSION_NAME)
            .put("appReleaseUrl", DEFAULT_GITHUB_RELEASES_URL)
        return obj.toString(2)
    }

    fun openReleasePage(context: Context, rawUrl: String) {
        val safeUrl = validateHttpsUrl(rawUrl) ?: DEFAULT_GITHUB_RELEASES_URL
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Could not open GitHub link.", Toast.LENGTH_SHORT).show()
        }
    }

    fun openGitHubRepo(context: Context) {
        openReleasePage(context, DEFAULT_GITHUB_REPO_URL)
    }

    fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return "Never checked"
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH)
        return fmt.format(Date(epochMs))
    }
}
