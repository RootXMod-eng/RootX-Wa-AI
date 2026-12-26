package com.example.ai

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val TAG = "CodeFileGenerator"

private val MAKE_FILE_BLOCK_REGEX = Regex(
    """\[\[MAKE_FILE:\s*([^\]]+?)\s*\]\]\s*([\s\S]*?)\s*\[\[/MAKE_FILE\]\]""",
    RegexOption.IGNORE_CASE
)
private val MAKE_FILE_OPEN_TAG_REGEX = Regex("""\[\[MAKE_FILE:[^\]]*\]\]""", RegexOption.IGNORE_CASE)
private val MAKE_FILE_CLOSE_TAG_REGEX = Regex("""\[\[/MAKE_FILE\]\]""", RegexOption.IGNORE_CASE)
private val FENCED_CODE_REGEX = Regex("""```([a-zA-Z0-9_+#.-]*)\s*\n([\s\S]*?)```""")

private val EXPLICIT_FILE_REQUEST_REGEX = Regex(
    """(?i)(\.(py|html|htm|css|java|js|ts|kt|json|xml|sql|csv|md|txt|sh|cpp|c)\b|\b(python|html|css|java|javascript|typescript|kotlin|json|sql|csv|markdown)\s*(file|code|script|page|program)\b|\b(file\s*(bana|banao|banado|bhejo|do|create|make|send))\b)"""
)

enum class FileCategory(val label: String) {
    IMAGE("Image"),
    PDF("PDF"),
    CODE("Code"),
    ZIP("ZIP"),
    DOC("Doc")
}

data class ParsedCodeFile(
    val fileName: String,
    val content: String
)

data class FileParseResult(
    val cleanText: String,
    val files: List<ParsedCodeFile>
)

data class GeneratedFileItem(
    val file: File,
    val displayName: String,
    val extension: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lineCount: Int,
    val category: FileCategory,
    val createdAtMs: Long
)

/**
 * Universal real file engine for ROOTX WA AI:
 * - Parses [[MAKE_FILE: name.ext]]...[[/MAKE_FILE]] (multi-file!) and fenced code fallbacks
 * - Writes real downloadable .py, .html, .css, .java, .js, .kt, .json, .xml, .sql, .csv, .md, .txt files
 * - Bundles multiple files into a real .zip archive using ZipOutputStream
 * - Saves any real file directly to device Downloads via MediaStore (zero permissions on API 29+)
 * - Scans & manages the persistent shared_media Files Vault
 */
object CodeFileGenerator {

    val SUPPORTED_CODE_EXTENSIONS = listOf(
        "py", "html", "css", "java", "js", "ts", "kt", "json", "xml", "sql", "csv", "md", "txt"
    )

    private val LANG_TO_EXT = mapOf(
        "python" to "py",
        "py" to "py",
        "html" to "html",
        "htm" to "html",
        "css" to "css",
        "java" to "java",
        "javascript" to "js",
        "js" to "js",
        "typescript" to "ts",
        "ts" to "ts",
        "kotlin" to "kt",
        "kt" to "kt",
        "json" to "json",
        "xml" to "xml",
        "sql" to "sql",
        "csv" to "csv",
        "markdown" to "md",
        "md" to "md",
        "text" to "txt",
        "txt" to "txt",
        "bash" to "sh",
        "sh" to "sh",
        "c" to "c",
        "cpp" to "cpp",
        "c++" to "cpp"
    )

    private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif")
    private val CODE_EXTS = setOf("py", "html", "htm", "css", "java", "js", "ts", "kt", "json", "xml", "sql", "sh", "c", "cpp", "php", "rb", "go", "rs")
    private val DOC_EXTS = setOf("txt", "md", "csv", "log", "rtf")

    fun vaultDir(context: Context): File = File(context.cacheDir, "shared_media").apply { mkdirs() }

    /**
     * Strips any raw [[MAKE_FILE:...]] markers during streaming so partial tags never flash in UI.
     */
    fun stripFileTagsForStreaming(text: String): String {
        val openIdx = text.indexOf("[[MAKE_FILE:", ignoreCase = true)
        val trimmed = if (openIdx >= 0) {
            val closeIdx = text.indexOf("[[/MAKE_FILE]]", startIndex = openIdx, ignoreCase = true)
            if (closeIdx < 0) text.substring(0, openIdx).trimEnd()
            else text
        } else text
        return trimmed
            .replace(MAKE_FILE_BLOCK_REGEX, "")
            .replace(MAKE_FILE_OPEN_TAG_REGEX, "")
            .replace(MAKE_FILE_CLOSE_TAG_REGEX, "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    /**
     * Parses [[MAKE_FILE: filename.ext]]...[[/MAKE_FILE]] blocks (supports multiple files!).
     * If none were emitted and the user explicitly requested a code/file extension,
     * automatically extracts fenced markdown code blocks into real files.
     */
    fun parseAndStripFileBlocks(rawText: String, userPromptHint: String = ""): FileParseResult {
        val extracted = mutableListOf<ParsedCodeFile>()
        val usedNames = mutableSetOf<String>()

        MAKE_FILE_BLOCK_REGEX.findAll(rawText).forEach { match ->
            val rawName = match.groupValues.getOrNull(1)?.trim().orEmpty()
            var body = match.groupValues.getOrNull(2).orEmpty().trim()
            // Strip accidental inner markdown fences inside [[MAKE_FILE]]
            val innerFence = FENCED_CODE_REGEX.find(body)
            if (innerFence != null && innerFence.range.first == 0 && innerFence.range.last >= body.length - 4) {
                body = innerFence.groupValues[2].trimEnd()
            }
            if (body.isNotEmpty()) {
                val safeName = uniqueFileName(sanitizeFileName(rawName, "script.txt"), usedNames)
                extracted.add(ParsedCodeFile(fileName = safeName, content = body))
            }
        }

        var cleaned = rawText
            .replace(MAKE_FILE_BLOCK_REGEX, "")
            .replace(MAKE_FILE_OPEN_TAG_REGEX, "")
            .replace(MAKE_FILE_CLOSE_TAG_REGEX, "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        // Fallback: detect fenced code blocks when user clearly asked for a file/script/code file
        if (extracted.isEmpty() && userPromptHint.isNotBlank() && EXPLICIT_FILE_REQUEST_REGEX.containsMatchIn(userPromptHint)) {
            val matches = FENCED_CODE_REGEX.findAll(rawText).toList()
            val explicitExt = Regex("""\.(py|html|htm|css|java|js|ts|kt|json|xml|sql|csv|md|txt|sh|cpp|c)\b""", RegexOption.IGNORE_CASE)
                .find(userPromptHint)?.groupValues?.getOrNull(1)?.lowercase(Locale.ENGLISH)
            matches.forEachIndexed { idx, match ->
                val lang = match.groupValues.getOrNull(1)?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
                val code = match.groupValues.getOrNull(2)?.trimEnd().orEmpty()
                if (code.length < 10) return@forEachIndexed
                val ext = LANG_TO_EXT[lang] ?: explicitExt ?: "txt"
                val base = guessBaseFileName(code, ext, userPromptHint, idx)
                val safeName = uniqueFileName(sanitizeFileName("$base.$ext", "file_${idx + 1}.$ext"), usedNames)
                extracted.add(ParsedCodeFile(fileName = safeName, content = code))
            }
            if (extracted.isNotEmpty()) {
                cleaned = cleaned.replace(FENCED_CODE_REGEX, "").replace(Regex("\n{3,}"), "\n\n").trim()
                if (cleaned.isBlank()) {
                    cleaned = "Real file${if (extracted.size > 1) "s" else ""} ready: ${extracted.joinToString(", ") { it.fileName }}"
                }
            }
        }

        return FileParseResult(cleanText = cleaned, files = extracted)
    }

    private fun guessBaseFileName(code: String, ext: String, prompt: String, index: Int): String {
        if (ext == "java") {
            val cls = Regex("""public\s+class\s+([A-Za-z_][A-Za-z0-9_]*)""").find(code)?.groupValues?.getOrNull(1)
            if (!cls.isNullOrBlank()) return cls
            return if (index == 0) "Main" else "Class${index + 1}"
        }
        if (ext == "html") {
            return if (index == 0) "index" else "page_${index + 1}"
        }
        if (ext == "css") {
            return if (index == 0) "style" else "style_${index + 1}"
        }
        val explicitFull = Regex("""([A-Za-z0-9_-]{2,28})\.(py|html|htm|css|java|js|ts|kt|json|xml|sql|csv|md|txt|sh|cpp|c)\b""", RegexOption.IGNORE_CASE)
            .find(prompt)?.groupValues?.getOrNull(1)
        if (!explicitFull.isNullOrBlank() && index == 0) return explicitFull
        val base = when (ext) {
            "py" -> "script"
            "js" -> "app"
            "ts" -> "index"
            "kt" -> "Main"
            "json" -> "data"
            "sql" -> "query"
            "csv" -> "data"
            "md" -> "notes"
            else -> "file"
        }
        return if (index == 0) base else "${base}_${index + 1}"
    }

    fun sanitizeFileName(rawName: String, fallback: String = "file.txt"): String {
        val baseOnly = rawName.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = baseOnly
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_', '.')
        if (cleaned.isBlank()) return fallback
        val dot = cleaned.lastIndexOf('.')
        return if (dot in 1 until cleaned.lastIndex) {
            val namePart = cleaned.substring(0, dot).take(36).ifBlank { "file" }
            val extPart = cleaned.substring(dot + 1).lowercase(Locale.ENGLISH).take(8).ifBlank { "txt" }
            "$namePart.$extPart"
        } else {
            val fbExt = fallback.substringAfterLast('.', "txt")
            "${cleaned.take(36)}.$fbExt"
        }
    }

    private fun uniqueFileName(candidate: String, used: MutableSet<String>): String {
        if (used.add(candidate.lowercase(Locale.ENGLISH))) return candidate
        val stem = candidate.substringBeforeLast('.', candidate)
        val ext = candidate.substringAfterLast('.', "txt")
        var n = 2
        while (true) {
            val next = "${stem}_$n.$ext"
            if (used.add(next.lowercase(Locale.ENGLISH))) return next
            n++
        }
    }

    fun mimeTypeFor(extension: String): String = when (extension.lowercase(Locale.ENGLISH)) {
        "py" -> "text/x-python"
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "java" -> "text/x-java-source"
        "js" -> "application/javascript"
        "ts" -> "text/plain"
        "kt" -> "text/plain"
        "json" -> "application/json"
        "xml" -> "application/xml"
        "sql" -> "text/plain"
        "csv" -> "text/csv"
        "md" -> "text/markdown"
        "txt", "log", "sh", "c", "cpp" -> "text/plain"
        "pdf" -> "application/pdf"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "zip" -> "application/zip"
        else -> "application/octet-stream"
    }

    fun categoryFor(extension: String): FileCategory = when (extension.lowercase(Locale.ENGLISH)) {
        in IMAGE_EXTS -> FileCategory.IMAGE
        "pdf" -> FileCategory.PDF
        in CODE_EXTS -> FileCategory.CODE
        "zip" -> FileCategory.ZIP
        in DOC_EXTS -> FileCategory.DOC
        else -> FileCategory.DOC
    }

    fun isTextInspectable(extension: String): Boolean {
        val ext = extension.lowercase(Locale.ENGLISH)
        return ext in CODE_EXTS || ext in DOC_EXTS
    }

    fun toVaultItem(file: File): GeneratedFileItem {
        val ext = file.extension.lowercase(Locale.ENGLISH)
        val lines = if (isTextInspectable(ext) && file.length() <= 512_000L) {
            runCatching { file.useLines { it.count() } }.getOrDefault(0)
        } else 0
        // Keep clean display name without trailing numeric millis if present
        val rawName = file.name
        return GeneratedFileItem(
            file = file,
            displayName = rawName,
            extension = ext,
            mimeType = mimeTypeFor(ext),
            sizeBytes = file.length(),
            lineCount = lines,
            category = categoryFor(ext),
            createdAtMs = file.lastModified()
        )
    }

    /**
     * Writes a real UTF-8 text/code file into cacheDir/shared_media/ preserving clean filename.
     */
    suspend fun writeFileToCache(
        context: Context,
        fileName: String,
        content: String
    ): GeneratedFileItem? = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = sanitizeFileName(fileName, "rootx_file.txt")
            val dir = vaultDir(context)
            // Keep original clean name when possible (e.g. calculator.py, index.html, Main.java)
            var target = File(dir, safeName)
            if (target.exists()) {
                val stem = safeName.substringBeforeLast('.', safeName)
                val ext = safeName.substringAfterLast('.', "txt")
                target = File(dir, "${stem}_${(System.currentTimeMillis() / 1000L) % 10000}.$ext")
            }
            FileOutputStream(target).use { out ->
                out.write(content.toByteArray(StandardCharsets.UTF_8))
            }
            toVaultItem(target)
        }.onFailure {
            Log.e(TAG, "writeFileToCache failed for $fileName", it)
        }.getOrNull()
    }

    /**
     * Bundles multiple real files into a single downloadable .zip archive.
     */
    suspend fun createZipBundle(
        context: Context,
        zipTitle: String,
        files: List<File>
    ): GeneratedFileItem? = withContext(Dispatchers.IO) {
        val existing = files.filter { it.exists() && it.isFile && it.length() > 0L }
        if (existing.isEmpty()) return@withContext null
        runCatching {
            val dir = vaultDir(context)
            val safeStem = zipTitle.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').ifBlank { "rootx_bundle" }.take(28)
            val zipFile = File(dir, "${safeStem}_${(System.currentTimeMillis() / 1000L) % 10000}.zip")
            val seenEntries = mutableSetOf<String>()
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                val buffer = ByteArray(8192)
                for (f in existing) {
                    val entryName = uniqueFileName(f.name, seenEntries)
                    zos.putNextEntry(ZipEntry(entryName))
                    BufferedInputStream(FileInputStream(f)).use { bis ->
                        var count: Int
                        while (bis.read(buffer).also { count = it } != -1) {
                            zos.write(buffer, 0, count)
                        }
                    }
                    zos.closeEntry()
                }
            }
            toVaultItem(zipFile)
        }.onFailure {
            Log.e(TAG, "createZipBundle failed", it)
        }.getOrNull()
    }

    /**
     * Zero-permission Save to Device Downloads via MediaStore.Downloads (API 29+).
     * Falls back cleanly to Android Share sheet on API < 29.
     */
    suspend fun saveToDownloads(
        context: Context,
        file: File,
        mimeType: String = mimeTypeFor(file.extension)
    ): Boolean = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val ok = runCatching {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ROOTX WA AI")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("MediaStore insert returned null")
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(file).use { input -> input.copyTo(out) }
                } ?: error("Failed to open output stream")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            }.onFailure {
                Log.e(TAG, "saveToDownloads failed for ${file.name}", it)
            }.getOrDefault(false)

            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    if (ok) "Saved to Downloads/ROOTX WA AI/${file.name}" else "Could not save file to Downloads",
                    Toast.LENGTH_SHORT
                ).show()
            }
            return@withContext ok
        } else {
            withContext(Dispatchers.Main) {
                WebMediaFinder.shareFileWithGrant(
                    context = context,
                    file = file,
                    mimeType = mimeType,
                    caption = file.name,
                    subject = file.name,
                    chooserTitle = "Save or share ${file.name}"
                )
            }
            return@withContext true
        }
    }

    /**
     * Lists all real generated/downloaded files in cacheDir/shared_media/ newest-first.
     */
    suspend fun listVaultFiles(context: Context): List<GeneratedFileItem> = withContext(Dispatchers.IO) {
        val dir = vaultDir(context)
        dir.listFiles()
            ?.filter { it.isFile && it.length() > 0L && !it.name.endsWith(".tmp") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { toVaultItem(it) }
            .orEmpty()
    }

    fun deleteVaultFile(file: File): Boolean = runCatching {
        if (file.exists()) file.delete() else false
    }.getOrDefault(false)

    suspend fun readTextPreview(file: File, maxChars: Int = 12_000): String = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) return@withContext ""
            val bytes = file.readBytes()
            val text = String(bytes, StandardCharsets.UTF_8)
            if (text.length > maxChars) "${text.take(maxChars)}\n\n... (preview truncated)" else text
        }.getOrDefault("Preview unavailable.")
    }

    fun formatSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.ENGLISH, "%.1f KB", bytes / 1024f)
        else -> String.format(Locale.ENGLISH, "%.2f MB", bytes / (1024f * 1024f))
    }

    fun stripTrailingUrlsNote(text: String): String {
        return text.replace(Regex("https?://\\S+"), "").replace(Regex("\n{3,}"), "\n\n").trim()
    }
}
