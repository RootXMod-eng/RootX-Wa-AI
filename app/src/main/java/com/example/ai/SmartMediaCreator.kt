package com.example.ai

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.widget.Toast
import com.example.data.DEFAULT_BOT_NAME
import com.example.data.DEFAULT_CREATOR_TEAM
import com.example.data.DEFAULT_DEVELOPER_NAME
import com.example.data.WhatsAppType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "SmartMediaCreator"

enum class PosterStyle(
    val label: String,
    val bgTop: Int,
    val bgBottom: Int,
    val cardColor: Int,
    val textColor: Int,
    val accentColor: Int,
    val metaColor: Int
) {
    PURE_WHITE(
        label = "Pure White",
        bgTop = AndroidColor.rgb(235, 244, 255),
        bgBottom = AndroidColor.rgb(255, 255, 255),
        cardColor = AndroidColor.WHITE,
        textColor = AndroidColor.rgb(15, 23, 42),
        accentColor = AndroidColor.rgb(15, 98, 254),
        metaColor = AndroidColor.rgb(100, 116, 139)
    ),
    OCEAN_CYAN(
        label = "Ocean Cyan",
        bgTop = AndroidColor.rgb(6, 104, 209),
        bgBottom = AndroidColor.rgb(14, 165, 233),
        cardColor = AndroidColor.argb(248, 255, 255, 255),
        textColor = AndroidColor.rgb(15, 23, 42),
        accentColor = AndroidColor.rgb(2, 132, 199),
        metaColor = AndroidColor.rgb(71, 85, 105)
    ),
    EMERALD_GLOW(
        label = "Emerald",
        bgTop = AndroidColor.rgb(5, 150, 105),
        bgBottom = AndroidColor.rgb(16, 185, 129),
        cardColor = AndroidColor.argb(248, 255, 255, 255),
        textColor = AndroidColor.rgb(15, 23, 42),
        accentColor = AndroidColor.rgb(5, 150, 105),
        metaColor = AndroidColor.rgb(71, 85, 105)
    ),
    OBSIDIAN(
        label = "Obsidian",
        bgTop = AndroidColor.rgb(15, 23, 42),
        bgBottom = AndroidColor.rgb(4, 9, 18),
        cardColor = AndroidColor.rgb(20, 31, 49),
        textColor = AndroidColor.rgb(241, 245, 249),
        accentColor = AndroidColor.rgb(56, 189, 248),
        metaColor = AndroidColor.rgb(148, 163, 184)
    )
}

enum class DirectChannel(val label: String) {
    WHATSAPP("WhatsApp"),
    WHATSAPP_BUSINESS("WA Business"),
    SMS("SMS")
}

/**
 * Real on-device studio creator for 1080x1350 PNG Poster/Quote cards (rendered with StaticLayout
 * for crisp Hindi/Devanagari matras, Urdu RTL, and emojis!) and direct WhatsApp/WA Biz/SMS openers.
 */
object SmartMediaCreator {

    suspend fun generatePosterFile(
        context: Context,
        title: String,
        body: String,
        style: PosterStyle = PosterStyle.PURE_WHITE
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val width = 1080
            val height = 1350
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // Gradient background
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    style.bgTop, style.bgBottom, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            // Soft ambient glow orbs
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(
                    42,
                    AndroidColor.red(style.accentColor),
                    AndroidColor.green(style.accentColor),
                    AndroidColor.blue(style.accentColor)
                )
            }
            canvas.drawCircle(width - 130f, 150f, 260f, glowPaint)
            canvas.drawCircle(140f, height - 160f, 230f, glowPaint)

            // Inner elevated studio card
            val cardRect = RectF(72f, 112f, width - 72f, height - 112f)
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(34, 15, 23, 42)
            }
            canvas.drawRoundRect(
                RectF(cardRect.left, cardRect.top + 16f, cardRect.right, cardRect.bottom + 16f),
                56f, 56f, shadowPaint
            )
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.cardColor }
            canvas.drawRoundRect(cardRect, 56f, 56f, cardPaint)

            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = 3f
                color = AndroidColor.argb(
                    68,
                    AndroidColor.red(style.accentColor),
                    AndroidColor.green(style.accentColor),
                    AndroidColor.blue(style.accentColor)
                )
            }
            canvas.drawRoundRect(cardRect, 56f, 56f, rimPaint)

            // Brand badge pill
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(
                    30,
                    AndroidColor.red(style.accentColor),
                    AndroidColor.green(style.accentColor),
                    AndroidColor.blue(style.accentColor)
                )
            }
            canvas.drawRoundRect(RectF(132f, 180f, 496f, 246f), 33f, 33f, pillPaint)
            val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.accentColor
                textSize = 29f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(DEFAULT_BOT_NAME, 168f, 224f, badgeTextPaint)

            val textWidth = width - 264

            // Heading with StaticLayout (Hindi/Emoji safe!)
            val cleanTitle = title.trim().ifBlank { "Smart Card" }.take(60)
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.accentColor
                textSize = 54f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val titleLayout = StaticLayout.Builder
                .obtain(cleanTitle, 0, cleanTitle.length, titlePaint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.08f)
                .setMaxLines(2)
                .build()
            var y = 286f
            canvas.save()
            canvas.translate(132f, y)
            titleLayout.draw(canvas)
            canvas.restore()
            y += titleLayout.height + 28f

            // Accent divider line
            val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(
                    70,
                    AndroidColor.red(style.metaColor),
                    AndroidColor.green(style.metaColor),
                    AndroidColor.blue(style.metaColor)
                )
                strokeWidth = 2.5f
            }
            canvas.drawLine(132f, y, width - 132f, y, divPaint)
            y += 42f

            // Body with StaticLayout (perfect Devanagari, Urdu RTL, Emojis & word wrap!)
            val cleanBody = body.trim().ifBlank { "Created with $DEFAULT_BOT_NAME" }
            val bodyLen = cleanBody.length
            val bodyFontSize = when {
                bodyLen > 900 -> 26f
                bodyLen > 600 -> 30f
                bodyLen > 380 -> 35f
                bodyLen > 200 -> 40f
                else -> 46f
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.textColor
                textSize = bodyFontSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val maxBodyHeight = ((height - 230f) - y).toInt().coerceAtLeast(100)
            val bodyLayout = StaticLayout.Builder
                .obtain(cleanBody, 0, cleanBody.length, bodyPaint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(8f, 1.18f)
                .build()
            canvas.save()
            canvas.translate(132f, y)
            canvas.clipRect(0f, 0f, textWidth.toFloat(), maxBodyHeight.toFloat())
            bodyLayout.draw(canvas)
            canvas.restore()

            // Footer watermark
            val stamp = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.metaColor
                textSize = 25f
            }
            canvas.drawText(
                "$DEFAULT_CREATOR_TEAM · $DEFAULT_DEVELOPER_NAME · $stamp",
                132f,
                height - 166f,
                footerPaint
            )

            val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
            val safe = cleanTitle.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "card" }.take(24)
            val file = File(dir, "rootx_${safe}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
            }
            bitmap.recycle()
            file
        }.onFailure {
            Log.e(TAG, "Failed to generate poster PNG", it)
        }.getOrNull()
    }

    suspend fun createAndSharePosterPng(
        context: Context,
        title: String,
        body: String,
        style: PosterStyle = PosterStyle.PURE_WHITE,
        targetPackage: String? = null
    ): Boolean {
        val file = generatePosterFile(context, title, body, style)
        if (file == null) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Could not create card image.", Toast.LENGTH_SHORT).show()
            }
            return false
        }
        withContext(Dispatchers.Main) {
            WebMediaFinder.shareFileWithGrant(
                context = context,
                file = file,
                mimeType = "image/png",
                caption = "${title.trim().ifBlank { "Card" }}\n\n$DEFAULT_BOT_NAME",
                subject = title.trim().ifBlank { "ROOTX WA AI Card" },
                chooserTitle = "Send Card Image to WhatsApp",
                targetPackage = targetPackage
            )
        }
        return true
    }

    /**
     * Opens real WhatsApp, WA Business, or carrier SMS composer pre-filled with recipient & message.
     * Zero dangerous SEND_SMS permission required.
     */
    fun openDirectComposer(
        context: Context,
        channel: DirectChannel,
        phoneNumber: String,
        message: String
    ): Boolean {
        val cleanPhone = phoneNumber.replace(Regex("[^0-9+]"), "").trim()
        val encodedText = URLEncoder.encode(message.trim(), "UTF-8")

        return runCatching {
            when (channel) {
                DirectChannel.SMS -> {
                    val smsUri = Uri.parse("smsto:$cleanPhone")
                    val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
                        putExtra("sms_body", message.trim())
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                DirectChannel.WHATSAPP, DirectChannel.WHATSAPP_BUSINESS -> {
                    val digitsOnly = cleanPhone.removePrefix("+")
                    val waUrl = if (digitsOnly.isNotEmpty()) {
                        "https://api.whatsapp.com/send?phone=$digitsOnly&text=$encodedText"
                    } else {
                        "https://api.whatsapp.com/send?text=$encodedText"
                    }
                    val targetPkg = if (channel == DirectChannel.WHATSAPP_BUSINESS) {
                        WhatsAppType.WHATSAPP_BUSINESS.packageName
                    } else {
                        WhatsAppType.WHATSAPP.packageName
                    }
                    val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                        setPackage(targetPkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    try {
                        context.startActivity(targeted)
                    } catch (_: Exception) {
                        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(fallback)
                    }
                }
            }
            true
        }.getOrElse {
            Log.e(TAG, "Failed to open direct composer for $channel", it)
            Toast.makeText(
                context,
                "Could not open ${channel.label} — check phone number & app install.",
                Toast.LENGTH_SHORT
            ).show()
            false
        }
    }
}
