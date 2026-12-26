package com.example.ai

import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.DEFAULT_BOT_NAME
import com.example.data.DEFAULT_CREATOR_TEAM
import com.example.data.DEFAULT_DEVELOPER_NAME
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "WebMediaFinder"
const val ROOTX_MEDIA_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) ROOTX-WA-AI/3.0 Chrome/126.0.0.0 Mobile Safari/537.36"

private val PHOTO_DIRECTIVE_REGEX = Regex("\\[\\[PHOTO_QUERY:\\s*([^\\]]+)\\]\\]", RegexOption.IGNORE_CASE)
private val PDF_DIRECTIVE_REGEX = Regex("\\[\\[PDF_QUERY:\\s*([^\\]]+)\\]\\]", RegexOption.IGNORE_CASE)
private val MAKE_PDF_DIRECTIVE_REGEX = Regex("\\[\\[MAKE_PDF:\\s*([^\\]]+)\\]\\]", RegexOption.IGNORE_CASE)

private val PHOTO_INTENT_REGEX = Regex(
    "(?i)\\b(photo|pic|pics|picture|image|img|tasveer|tasvir|wallpaper|foto|photto)\\b"
)
private val PDF_MAKE_INTENT_REGEX = Regex(
    "(?i)(pdf\\s*(bana|banao|banado|banana|create|make|generate|likh|tyar|taiyar)|(?:bana|banao|create|make|generate)\\s*(?:a|an|ek|mujhe|meri|mera)?\\s*pdf)"
)
private val PDF_FIND_INTENT_REGEX = Regex(
    "(?i)\\b(pdf\\s*(do|bhejo|dikhao|find|search|chahiye|download|mil)|(?:find|search|send)\\s*.*pdf)\\b"
)

data class LiveWebPhoto(
    val title: String,
    val thumbnailUrl: String,
    val fullUrl: String,
    val sourcePageUrl: String,
    val sourceName: String = "Internet",
    val width: Int = 0,
    val height: Int = 0
)

data class LiveWebPdf(
    val title: String,
    val pdfUrl: String,
    val sourcePageUrl: String,
    val sizeKb: Int = 0
)

data class ParsedDirectives(
    val cleanText: String,
    val photoQuery: String? = null,
    val pdfQuery: String? = null,
    val makePdfTitle: String? = null
)

/**
 * Real live internet photo & PDF engine:
 * - Searches 3 real zero-key public APIs: Wikimedia Commons, Openverse, and Wikipedia
 * - Downloads actual image/PDF bytes into cacheDir/shared_media
 * - Generates real styled multi-page A4 PDFs with StaticLayout (perfect Hindi/Devanagari, Urdu RTL, Emojis!)
 * - Shares real files reliably on Xiaomi HyperOS / MIUI / Samsung / Pixel via ClipData + FileProvider
 */
object WebMediaFinder {

    val mediaHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", ROOTX_MEDIA_USER_AGENT)
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    fun parseAndStripDirectives(rawText: String): ParsedDirectives {
        val photoQuery = PHOTO_DIRECTIVE_REGEX.find(rawText)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        val pdfQuery = PDF_DIRECTIVE_REGEX.find(rawText)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        val makePdfTitle = MAKE_PDF_DIRECTIVE_REGEX.find(rawText)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }

        val cleaned = rawText
            .replace(PHOTO_DIRECTIVE_REGEX, "")
            .replace(PDF_DIRECTIVE_REGEX, "")
            .replace(MAKE_PDF_DIRECTIVE_REGEX, "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        return ParsedDirectives(
            cleanText = cleaned,
            photoQuery = photoQuery,
            pdfQuery = pdfQuery,
            makePdfTitle = makePdfTitle
        )
    }

    private val CAPABILITY_QUESTION_REGEX = Regex(
        """(?i)(kya\s+(?:tum|aap|tu)\s+.*(sakte|sakta|sakti|paoge|paaoge|pao|do|bhej)|(?:image|photo|pic|tasveer|pdf|file).*(?:de|bhej|bana|send|give|make).*(?:sakte|sakta|sakti|paoge|paaoge|pao)|can\s+you\s+(?:send|give|make|create|find|show)|are\s+you\s+able\s+to)"""
    )

    private val PRONOUN_OR_FILLER_ONLY_REGEX = Regex(
        """(?i)^(tum|tu|tujhe|tumhe|aap|aapko|tera|teri|tere|mera|meri|mere|hum|main|mai|ye|yeh|wo|woh|koi|kuch|kuchh|kya|kaise|kaisa|kaisi|kahan|kaha|kab|kyu|kyun|hi|hello|bhai|yaar|bro|sir|mam|ok|okay|haan|han|nahi|nahin|test)$"""
    )

    /**
     * Deterministic fallback intent extractor so Hindi / Hinglish / English photo & PDF requests
     * trigger real live photo search or real PDF creation — while strictly IGNORING capability
     * questions like "Tum kya image de sakte ho?" or "Can you send photos?".
     */
    fun mergeWithFallbackDirectives(userText: String, parsed: ParsedDirectives): ParsedDirectives {
        val raw = userText.trim()
        if (raw.isBlank()) return parsed

        // Avoid triggering photo search on photo analysis OR capability questions
        val isAnalyzingUploadedPhoto = Regex("(?i)(is\\s+photo|this\\s+photo|this\\s+image|isme\\s+kya|what\\s+is\\s+in\\s+this)").containsMatchIn(raw)
        val isCapabilityQuestion = CAPABILITY_QUESTION_REGEX.containsMatchIn(raw)

        val photoQuery = parsed.photoQuery ?: if (!isAnalyzingUploadedPhoto && !isCapabilityQuestion && PHOTO_INTENT_REGEX.containsMatchIn(raw)) {
            extractCleanTopic(raw)
        } else null

        val makePdfTitle = parsed.makePdfTitle ?: if (!isCapabilityQuestion && PDF_MAKE_INTENT_REGEX.containsMatchIn(raw)) {
            extractCleanTopic(raw)?.replaceFirstChar { it.uppercaseChar() }?.take(46) ?: "ROOTX WA AI Notes"
        } else null

        val pdfQuery = parsed.pdfQuery ?: if (makePdfTitle == null && !isCapabilityQuestion && PDF_FIND_INTENT_REGEX.containsMatchIn(raw)) {
            extractCleanTopic(raw)
        } else null

        return parsed.copy(
            photoQuery = photoQuery,
            pdfQuery = pdfQuery,
            makePdfTitle = makePdfTitle
        )
    }

    private fun extractCleanTopic(raw: String): String? {
        val cleaned = raw
            .replace(Regex("""(?i)\b(ki|ka|ke|ko|se|mein|me|ek|mujhe|mujhko|mera|meri|mere|apni|apna|apne|tum|tu|tujhe|tumhe|tumhara|tumhari|tumhare|tere|teri|tera|aap|aapko|aapka|aapki|aapke|main|mai|hum|ham|ye|yeh|wo|woh|koi|kuch|kuchh|bhi|please|plz|pls|bhai|yaar|bro|dost|sir|zara|jara|real|live|internet|web|google|online|hd|4k|photo|photos|pic|pics|picture|pictures|image|images|img|tasveer|tasvir|wallpaper|wallpapers|foto|photto|pdf|notes|note|document|doc|file|files|bana|banao|banado|banana|banakar|create|make|generate|likh|likhkar|tyar|taiyar|do|de|dedo|dein|dijiye|bhejo|bhej|bhejna|bhejdo|dikhao|dikha|send|give|show|find|search|chahiye|download|mil|sakto|sakte|sakta|sakti|paoge|paaoge|pao|ho|hai|hain|hoga|kya|kaise|kaisa|kaisi|kahan|kaha|kab|kyu|kyun|aur|and|the|for|of|about|on|a|an|in|is|are|can|could|will|would|you|your|me|my|to|this|that|it|some|any|what|which|how|why|when|where|tell|explain|batao|bata|samajh|samjho|samjh)\b"""), " ")
            .replace(Regex("""[^\p{L}\p{N}\s-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.length < 3) return null
        if (PRONOUN_OR_FILLER_ONLY_REGEX.matches(cleaned)) return null
        return cleaned.take(60)
    }

    /**
     * Searches real, live internet photos across 3 zero-key APIs:
     * 1. Wikimedia Commons bitmap search
     * 2. Openverse global Creative Commons real photo search
     * 3. Wikipedia REST summary + pageimages search fallback
     */
    suspend fun searchLivePhotos(query: String, limit: Int = 6): List<LiveWebPhoto> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val results = mutableListOf<LiveWebPhoto>()

        // 1. Wikimedia Commons (properly encoded query)
        runCatching {
            val encoded = URLEncoder.encode("$trimmed filetype:bitmap", "UTF-8")
            val url = "https://commons.wikimedia.org/w/api.php" +
                "?action=query&generator=search&gsrnamespace=6" +
                "&gsrsearch=$encoded&gsrlimit=${limit * 2}" +
                "&prop=imageinfo&iiprop=url|mime|size&iiurlwidth=960&format=json"
            val req = Request.Builder().url(url).build()
            mediaHttpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@runCatching
                val pages = JSONObject(response.body?.string().orEmpty())
                    .optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching
                val keys = pages.keys()
                while (keys.hasNext()) {
                    val page = pages.optJSONObject(keys.next()) ?: continue
                    val rawTitle = page.optString("title").removePrefix("File:").substringBeforeLast(".")
                    val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                    val mime = info.optString("mime").lowercase()
                    if (mime !in setOf("image/jpeg", "image/jpg", "image/png", "image/webp")) continue
                    val width = info.optInt("width", 0)
                    val height = info.optInt("height", 0)
                    if (width in 1..250 || height in 1..180) continue
                    val thumb = info.optString("thumburl").ifBlank { info.optString("url") }
                    val full = info.optString("url").ifBlank { thumb }
                    val descUrl = info.optString("descriptionurl").ifBlank { full }
                    if (thumb.startsWith("https://")) {
                        results.add(
                            LiveWebPhoto(
                                title = rawTitle.replace("_", " ").take(80),
                                thumbnailUrl = thumb,
                                fullUrl = full,
                                sourcePageUrl = descUrl,
                                sourceName = "Wikimedia Commons",
                                width = width,
                                height = height
                            )
                        )
                    }
                }
            }
        }.onFailure {
            Log.w(TAG, "Wikimedia photo search failed for '$trimmed'", it)
        }

        // 2. Openverse live photo API (great for everyday objects, cars, bikes, food, nature, gadgets!)
        if (results.size < limit) {
            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = "https://api.openverse.org/v1/images/?q=$encoded&page_size=${limit * 2}&mature=false"
                val req = Request.Builder().url(url).build()
                mediaHttpClient.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching
                    val items = JSONObject(response.body?.string().orEmpty()).optJSONArray("results") ?: return@runCatching
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        val thumb = obj.optString("thumbnail")
                        val full = obj.optString("url").ifBlank { thumb }
                        val bestThumb = thumb.ifBlank { full }
                        if (!bestThumb.startsWith("https://")) continue
                        val title = obj.optString("title").ifBlank { trimmed }.take(80)
                        val pageUrl = obj.optString("foreign_landing_url").ifBlank { full }
                        results.add(
                            LiveWebPhoto(
                                title = title,
                                thumbnailUrl = bestThumb,
                                fullUrl = full,
                                sourcePageUrl = pageUrl,
                                sourceName = "Openverse Web",
                                width = obj.optInt("width", 0),
                                height = obj.optInt("height", 0)
                            )
                        )
                    }
                }
            }.onFailure {
                Log.w(TAG, "Openverse photo search failed for '$trimmed'", it)
            }
        }

        // 3. Wikipedia REST summary + pageimages fallback (exact famous entities, landmarks, people)
        if (results.size < 2) {
            runCatching {
                val wikiSlug = URLEncoder.encode(trimmed.replace(" ", "_"), "UTF-8")
                val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$wikiSlug"
                val req = Request.Builder().url(url).build()
                mediaHttpClient.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching
                    val json = JSONObject(response.body?.string().orEmpty())
                    val pageTitle = json.optString("title").ifBlank { trimmed }
                    val thumb = json.optJSONObject("thumbnail")?.optString("source").orEmpty()
                    val original = json.optJSONObject("originalimage")?.optString("source").orEmpty()
                    val pageUrl = json.optJSONObject("content_urls")?.optJSONObject("mobile")?.optString("page")
                        ?: "https://en.wikipedia.org/wiki/$wikiSlug"
                    val bestThumb = thumb.ifBlank { original }
                    val bestFull = original.ifBlank { thumb }
                    if (bestThumb.startsWith("https://") && results.none { it.fullUrl == bestFull }) {
                        results.add(
                            0,
                            LiveWebPhoto(
                                title = pageTitle,
                                thumbnailUrl = bestThumb,
                                fullUrl = bestFull,
                                sourcePageUrl = pageUrl,
                                sourceName = "Wikipedia"
                            )
                        )
                    }
                }
            }.onFailure {
                Log.w(TAG, "Wikipedia summary fallback failed for '$trimmed'", it)
            }
        }

        // 4. Wikipedia Search pageimages (when exact slug misses e.g. "red ferrari sports car")
        if (results.size < 2) {
            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = "https://en.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$encoded&gsrlimit=6&prop=pageimages&pithumbsize=960&format=json"
                val req = Request.Builder().url(url).build()
                mediaHttpClient.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching
                    val pages = JSONObject(response.body?.string().orEmpty())
                        .optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching
                    val keys = pages.keys()
                    while (keys.hasNext()) {
                        val page = pages.optJSONObject(keys.next()) ?: continue
                        val thumb = page.optJSONObject("thumbnail")?.optString("source").orEmpty()
                        if (!thumb.startsWith("https://")) continue
                        val title = page.optString("title").ifBlank { trimmed }
                        results.add(
                            LiveWebPhoto(
                                title = title,
                                thumbnailUrl = thumb,
                                fullUrl = thumb,
                                sourcePageUrl = "https://en.wikipedia.org/wiki/${URLEncoder.encode(title.replace(" ", "_"), "UTF-8")}",
                                sourceName = "Wikipedia"
                            )
                        )
                    }
                }
            }.onFailure {
                Log.w(TAG, "Wikipedia search pageimages failed for '$trimmed'", it)
            }
        }

        results.distinctBy { it.thumbnailUrl }.take(limit)
    }

    /**
     * Searches real, live downloadable PDF files from Wikimedia Commons.
     */
    suspend fun searchLivePdfs(query: String, limit: Int = 4): List<LiveWebPdf> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val encoded = URLEncoder.encode("$trimmed filetype:pdf", "UTF-8")
        val results = mutableListOf<LiveWebPdf>()

        runCatching {
            val url = "https://commons.wikimedia.org/w/api.php" +
                "?action=query&generator=search&gsrnamespace=6" +
                "&gsrsearch=$encoded&gsrlimit=${limit * 2}" +
                "&prop=imageinfo&iiprop=url|mime|size&format=json"
            val req = Request.Builder().url(url).build()
            mediaHttpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@runCatching
                val pages = JSONObject(response.body?.string().orEmpty())
                    .optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching
                val keys = pages.keys()
                while (keys.hasNext()) {
                    val page = pages.optJSONObject(keys.next()) ?: continue
                    val rawTitle = page.optString("title").removePrefix("File:").replace("_", " ")
                    val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                    val mime = info.optString("mime").lowercase()
                    val pdfUrl = info.optString("url")
                    if (mime != "application/pdf" && !pdfUrl.endsWith(".pdf", true)) continue
                    val sizeKb = (info.optLong("size", 0L) / 1024L).toInt()
                    val descUrl = info.optString("descriptionurl").ifBlank { pdfUrl }
                    if (pdfUrl.startsWith("https://")) {
                        results.add(
                            LiveWebPdf(
                                title = rawTitle.take(80),
                                pdfUrl = pdfUrl,
                                sourcePageUrl = descUrl,
                                sizeKb = sizeKb
                            )
                        )
                    }
                }
            }
        }.onFailure {
            Log.w(TAG, "Live PDF search failed for '$trimmed'", it)
        }
        results.take(limit)
    }

    /**
     * Downloads a real live internet photo to cacheDir/shared_media/ and returns the File.
     */
    suspend fun downloadPhotoToCache(context: Context, photo: LiveWebPhoto): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
            val safeName = photo.title.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "live_photo" }.take(28)
            val candidates = listOf(photo.thumbnailUrl, photo.fullUrl).filter { it.startsWith("https://") }.distinct()
            var bytes: ByteArray? = null
            var ext = "jpg"
            for (url in candidates) {
                runCatching {
                    val req = Request.Builder().url(url).build()
                    mediaHttpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val ct = resp.header("Content-Type").orEmpty().lowercase()
                            if (ct.startsWith("text/") || ct.contains("json") || ct.contains("xml")) {
                                return@use
                            }
                            val data = resp.body?.bytes()
                            if (data != null && data.size > 1024) {
                                bytes = data
                                ext = when {
                                    "png" in ct -> "png"
                                    "webp" in ct -> "webp"
                                    else -> "jpg"
                                }
                            }
                        }
                    }
                }
                if (bytes != null) break
            }
            val finalBytes = bytes ?: error("Empty or unreachable image")
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.$ext")
            FileOutputStream(file).use { it.write(finalBytes) }
            file
        }.onFailure {
            Log.w(TAG, "downloadPhotoToCache failed for ${photo.title}", it)
        }.getOrNull()
    }

    /**
     * Downloads a real live internet photo and opens WhatsApp / Share Sheet with ClipData URI grant.
     */
    suspend fun downloadAndSharePhoto(
        context: Context,
        photo: LiveWebPhoto,
        targetPackage: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val file = downloadPhotoToCache(context, photo)
        if (file == null) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Could not download photo — opening link instead", Toast.LENGTH_SHORT).show()
                openUrl(context, photo.fullUrl)
            }
            return@withContext false
        }
        val mime = when (file.extension.lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
        withContext(Dispatchers.Main) {
            shareFileWithGrant(
                context = context,
                file = file,
                mimeType = mime,
                caption = "${photo.title}\nSource: ${photo.sourcePageUrl}",
                subject = photo.title,
                chooserTitle = "Send live photo to WhatsApp",
                targetPackage = targetPackage
            )
        }
        true
    }

    /**
     * Downloads a real live web PDF file to cacheDir/shared_media/ and returns the File.
     */
    suspend fun downloadPdfToCache(context: Context, pdf: LiveWebPdf): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
            val safeName = pdf.title.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "web_doc" }.take(32)
            val maxPdfBytes = 25 * 1024 * 1024
            val req = Request.Builder().url(pdf.pdfUrl).build()
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.pdf")
            var written = false
            try {
                mediaHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    if (contentLength > maxPdfBytes) error("PDF exceeds 25 MB limit")
                    val bodyStream = resp.body?.byteStream() ?: error("Empty PDF response")
                    bodyStream.use { input ->
                        FileOutputStream(file).use { out ->
                            val buf = ByteArray(16 * 1024)
                            var total = 0L
                            var checkedHeader = false
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                if (!checkedHeader) {
                                    checkedHeader = true
                                    val header = if (read >= 4) String(buf, 0, 4, Charsets.US_ASCII) else ""
                                    if (!header.startsWith("%PDF")) error("Response is not a valid PDF")
                                }
                                total += read
                                if (total > maxPdfBytes) error("PDF exceeds 25 MB limit")
                                out.write(buf, 0, read)
                            }
                            if (total < 100L) error("PDF file is empty")
                            written = true
                        }
                    }
                }
            } finally {
                if (!written && file.exists()) file.delete()
            }
            file
        }.onFailure {
            Log.w(TAG, "Failed to download live PDF", it)
        }.getOrNull()
    }

    /**
     * Downloads a real live web PDF file to cacheDir/shared_media/ and shares the actual .pdf
     * document directly to WhatsApp via FileProvider + ClipData.
     */
    suspend fun downloadAndSharePdf(
        context: Context,
        pdf: LiveWebPdf,
        targetPackage: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val file = downloadPdfToCache(context, pdf)
        if (file == null) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Could not download PDF — opening in browser", Toast.LENGTH_SHORT).show()
                openUrl(context, pdf.pdfUrl)
            }
            return@withContext false
        }
        withContext(Dispatchers.Main) {
            shareFileWithGrant(
                context = context,
                file = file,
                mimeType = "application/pdf",
                caption = pdf.title,
                subject = pdf.title,
                chooserTitle = "Send PDF to WhatsApp",
                targetPackage = targetPackage
            )
        }
        true
    }

    /**
     * Generates a real styled multi-page A4 PDF file on-device using Android's PdfDocument +
     * StaticLayout (perfect Hindi/Devanagari matras, Urdu RTL, Emojis, crisp wrapping!).
     */
    suspend fun generatePdfFile(
        context: Context,
        title: String,
        contentText: String
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.trim().ifBlank { "ROOTX WA AI Document" }
            val cleanBody = contentText.trim().ifBlank { "Created with $DEFAULT_BOT_NAME" }
            val pdfDoc = PdfDocument()
            val pageWidth = 595 // A4 pt
            val pageHeight = 842 // A4 pt
            val margin = 40f
            val contentWidth = (pageWidth - margin * 2).toInt()
            val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())

            val headerBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, pageWidth.toFloat(), 110f,
                    AndroidColor.rgb(15, 98, 254),
                    AndroidColor.rgb(14, 165, 233),
                    Shader.TileMode.CLAMP
                )
            }
            val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(220, 255, 255, 255)
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.WHITE
                textSize = 19f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(100, 116, 139)
                textSize = 9.5f
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(15, 23, 42)
                textSize = 12f
            }
            val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(214, 224, 240)
                strokeWidth = 1f
            }
            val softBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(241, 246, 255)
            }

            // Build full StaticLayout so Devanagari/Hindi matras, Urdu, emojis & line wraps render properly!
            val fullLayout = StaticLayout.Builder
                .obtain(cleanBody, 0, cleanBody.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4.5f, 1.15f)
                .setIncludePad(true)
                .build()

            val totalLines = fullLayout.lineCount
            var startLine = 0
            var pageNum = 1

            while (startLine < totalLines || pageNum == 1) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                val page = pdfDoc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(AndroidColor.WHITE)

                var y = 44f
                if (pageNum == 1) {
                    // Branded A4 top cover banner
                    canvas.drawRect(0f, 0f, pageWidth.toFloat(), 112f, headerBarPaint)
                    canvas.drawText("$DEFAULT_BOT_NAME  ·  OFFICIAL DOCUMENT", margin, 32f, brandPaint)
                    val titleLayout = StaticLayout.Builder
                        .obtain(cleanTitle.take(72), 0, cleanTitle.take(72).length, titlePaint, contentWidth)
                        .setMaxLines(2)
                        .build()
                    canvas.save()
                    canvas.translate(margin, 44f)
                    titleLayout.draw(canvas)
                    canvas.restore()

                    // Meta info chip strip
                    canvas.drawRoundRect(RectF(margin, 126f, pageWidth - margin, 152f), 8f, 8f, softBoxPaint)
                    canvas.drawText(
                        "Generated: $stamp   ·   $DEFAULT_CREATOR_TEAM ($DEFAULT_DEVELOPER_NAME)",
                        margin + 12f,
                        142f,
                        metaPaint
                    )
                    y = 174f
                }

                val availableHeight = (pageHeight - 58f) - y
                var endLine = startLine
                val startTop = if (startLine < totalLines) fullLayout.getLineTop(startLine) else 0
                while (endLine < totalLines && (fullLayout.getLineBottom(endLine) - startTop) <= availableHeight) {
                    endLine++
                }
                if (endLine == startLine && startLine < totalLines) {
                    endLine = startLine + 1
                }

                if (startLine < endLine) {
                    val clipHeight = (fullLayout.getLineBottom(endLine - 1) - startTop).toFloat()
                    canvas.save()
                    canvas.translate(margin, y)
                    canvas.clipRect(0f, 0f, contentWidth.toFloat(), clipHeight)
                    canvas.translate(0f, -startTop.toFloat())
                    fullLayout.draw(canvas)
                    canvas.restore()
                }

                // Footer divider + page number
                canvas.drawLine(margin, pageHeight - 40f, pageWidth - margin, pageHeight - 40f, rulePaint)
                canvas.drawText(
                    "$DEFAULT_BOT_NAME · $DEFAULT_CREATOR_TEAM",
                    margin,
                    pageHeight - 24f,
                    metaPaint
                )
                canvas.drawText("Page $pageNum", pageWidth - margin - 38f, pageHeight - 24f, metaPaint)

                pdfDoc.finishPage(page)
                startLine = endLine
                pageNum++
                if (pageNum > 20) break
            }

            val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
            val safeName = cleanTitle.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "rootx_doc" }.take(32)
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { pdfDoc.writeTo(it) }
            pdfDoc.close()
            file
        }.onFailure {
            Log.e(TAG, "Failed to generate PDF file", it)
        }.getOrNull()
    }

    /**
     * Generates a real styled multi-page PDF on-device and opens WhatsApp / Share Sheet reliably.
     */
    suspend fun createAndSharePdf(
        context: Context,
        title: String,
        contentText: String,
        targetPackage: String? = null
    ): Boolean {
        val file = generatePdfFile(context, title, contentText)
        if (file == null) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Could not generate PDF.", Toast.LENGTH_SHORT).show()
            }
            return false
        }
        withContext(Dispatchers.Main) {
            shareFileWithGrant(
                context = context,
                file = file,
                mimeType = "application/pdf",
                caption = "${title.trim().ifBlank { "Document" }}\n\n$DEFAULT_BOT_NAME",
                subject = title.trim().ifBlank { "ROOTX WA AI PDF" },
                chooserTitle = "Send PDF to WhatsApp",
                targetPackage = targetPackage
            )
        }
        return true
    }

    /**
     * Reliably shares a cacheDir FileProvider file across Pixel, Samsung OneUI, and Xiaomi HyperOS/MIUI
     * by attaching ClipData + FLAG_GRANT_READ_URI_PERMISSION on BOTH target and chooser intents.
     */
    fun shareFileWithGrant(
        context: Context,
        file: File,
        mimeType: String,
        caption: String,
        subject: String,
        chooserTitle: String,
        targetPackage: String? = null
    ): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val clip = ClipData.newRawUri(subject, uri)

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, caption)
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (!targetPackage.isNullOrBlank()) {
            val targeted = Intent(baseIntent).apply { setPackage(targetPackage) }
            try {
                context.startActivity(targeted)
                return@runCatching true
            } catch (_: Exception) {
                // Fall back to chooser if specific WhatsApp flavor isn't installed
            }
        }

        val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrElse {
        Log.e(TAG, "Failed to share file ${file.name}", it)
        Toast.makeText(context, "Could not open share sheet.", Toast.LENGTH_SHORT).show()
        false
    }

    /**
     * Launches WhatsApp / WA Business ACTION_SEND directly (with optional "jid" extra to jump
     * straight into the exact contact's media preview screen without picker when JID is known).
     */
    fun launchDirectWhatsAppMediaIntent(
        context: Context,
        file: File,
        mimeType: String,
        caption: String,
        targetPackage: String,
        jid: String? = null
    ): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val clip = ClipData.newRawUri(file.name, uri)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            setPackage(targetPackage)
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
            }
            if (!jid.isNullOrBlank()) {
                putExtra("jid", jid)
            }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.grantUriPermission(targetPackage, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(intent)
        true
    }.getOrElse {
        Log.w(TAG, "launchDirectWhatsAppMediaIntent failed for $targetPackage / jid=$jid", it)
        false
    }

    /**
     * Creates a PendingIntent for a notification action that directly opens WhatsApp/Chooser
     * with the generated real PDF or downloaded live photo attached.
     */
    fun buildSharePendingIntent(
        context: Context,
        file: File,
        mimeType: String,
        caption: String,
        title: String,
        requestCode: Int
    ): PendingIntent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val clip = ClipData.newRawUri(title, uri)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, caption)
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(share, "Send to WhatsApp").apply {
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            chooser,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun openUrl(context: Context, url: String) {
        if (url.isBlank()) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Could not open link.", Toast.LENGTH_SHORT).show()
        }
    }
}
