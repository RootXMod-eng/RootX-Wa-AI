package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream

private const val MAX_RAW_MEDIA_BYTES = 12 * 1024 * 1024 // 12 MB safe limit below Gemini 20 MB inline limit
private const val MAX_IMAGE_DIMENSION = 1280

enum class MediaKind(val label: String) {
    PHOTO("Photo"),
    PDF("PDF"),
    AUDIO("Voice/Audio")
}

data class MediaAttachment(
    val kind: MediaKind,
    val displayName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val previewUri: String? = null
) {
    val sizeKb: Int get() = (bytes.size / 1024).coerceAtLeast(1)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MediaAttachment) return false
        return kind == other.kind &&
            displayName == other.displayName &&
            mimeType == other.mimeType &&
            bytes.contentEquals(other.bytes) &&
            previewUri == other.previewUri
    }

    override fun hashCode(): Int {
        var result = kind.hashCode()
        result = 31 * result + displayName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + (previewUri?.hashCode() ?: 0)
        return result
    }
}

object MediaAttachmentLoader {

    fun loadFromUri(context: Context, uri: Uri, hintKind: MediaKind): Result<MediaAttachment> = runCatching {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri).orEmpty().ifBlank {
            when (hintKind) {
                MediaKind.PHOTO -> "image/jpeg"
                MediaKind.PDF -> "application/pdf"
                MediaKind.AUDIO -> "audio/mpeg"
            }
        }
        val displayName = resolveDisplayName(context, uri) ?: when (hintKind) {
            MediaKind.PHOTO -> "photo.jpg"
            MediaKind.PDF -> "document.pdf"
            MediaKind.AUDIO -> "voice_note.m4a"
        }

        val kind = when {
            rawMime.startsWith("image/") -> MediaKind.PHOTO
            rawMime.equals("application/pdf", ignoreCase = true) || displayName.endsWith(".pdf", true) -> MediaKind.PDF
            rawMime.startsWith("audio/") -> MediaKind.AUDIO
            else -> hintKind
        }

        val rawBytes = resolver.openInputStream(uri)?.use { stream ->
            stream.readBytesLimited(MAX_RAW_MEDIA_BYTES + 1)
        } ?: error("Could not read selected file.")

        if (kind == MediaKind.PHOTO) {
            val compressed = compressImageBytes(rawBytes)
            MediaAttachment(
                kind = MediaKind.PHOTO,
                displayName = displayName,
                mimeType = "image/jpeg",
                bytes = compressed,
                previewUri = uri.toString()
            )
        } else {
            if (rawBytes.size > MAX_RAW_MEDIA_BYTES) {
                error("File is too large (${rawBytes.size / (1024 * 1024)} MB). Please pick a file under 12 MB.")
            }
            val safeMime = when {
                kind == MediaKind.PDF -> "application/pdf"
                rawMime.startsWith("audio/") -> rawMime
                else -> "audio/mpeg"
            }
            MediaAttachment(
                kind = kind,
                displayName = displayName,
                mimeType = safeMime,
                bytes = rawBytes,
                previewUri = uri.toString()
            )
        }
    }

    fun fromBitmap(bitmap: Bitmap, label: String = "whatsapp_photo.jpg"): MediaAttachment {
        val scaled = scaleBitmapDown(bitmap, MAX_IMAGE_DIMENSION)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        if (scaled !== bitmap) scaled.recycle()
        return MediaAttachment(
            kind = MediaKind.PHOTO,
            displayName = label,
            mimeType = "image/jpeg",
            bytes = out.toByteArray()
        )
    }

    private fun compressImageBytes(rawBytes: ByteArray): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION * 2 ||
            bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION * 2
        ) {
            sampleSize *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: return rawBytes.takeIf { it.size <= MAX_RAW_MEDIA_BYTES }
            ?: error("Selected image is too large or unsupported.")
        val scaled = scaleBitmapDown(decoded, MAX_IMAGE_DIMENSION)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        return out.toByteArray()
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, nw, nh, true)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = read(chunk)
            if (read <= 0) break
            total += read
            if (total > limit) {
                error("File exceeds 12 MB safe limit.")
            }
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }
}
