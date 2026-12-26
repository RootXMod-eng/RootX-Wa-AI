package com.example.ai

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs

private const val TAG = "SmartToolsEngine"

data class LiveWeatherInfo(
    val city: String,
    val country: String,
    val tempC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val condition: String
) {
    fun toShareText(): String = buildString {
        append("🌤 Live Weather — $city")
        if (country.isNotBlank()) append(", $country")
        append("\n")
        append("Temperature: ${String.format(Locale.US, "%.1f", tempC)}°C (Feels like ${String.format(Locale.US, "%.1f", feelsLikeC)}°C)\n")
        append("Condition: $condition\n")
        append("Humidity: $humidityPercent% | Wind: ${String.format(Locale.US, "%.1f", windKmh)} km/h")
    }
}

data class LiveCurrencyResult(
    val amount: Double,
    val from: String,
    val to: String,
    val converted: Double,
    val rate: Double,
    val date: String
) {
    fun toShareText(): String =
        "💱 Live Exchange Rate ($date)\n" +
            "${formatSmartNumber(amount)} $from = ${formatSmartNumber(converted)} $to\n" +
            "(1 $from = ${String.format(Locale.US, "%.4f", rate)} $to)"
}

/**
 * 100% real, zero-API-key, zero-mock power tools engine:
 * - Live Weather via Open-Meteo (geocoding + forecast)
 * - Live Currency Conversion via Frankfurter (ECB daily rates)
 * - Exact offline Arithmetic / GST / Percentage evaluator
 * - Live Wikipedia instant summary lookup
 * - Zero-permission Android Alarm / Calendar intents
 */
object SmartToolsEngine {

    val SUPPORTED_CURRENCIES = listOf("INR", "USD", "EUR", "GBP", "AED", "SAR", "JPY", "AUD", "CAD", "SGD")

    private val WEATHER_REGEX = Regex(
        """(?i)\b(?:weather|mausam|temperature|temp|barish|rain|garmi|sardi)\b(?:\s+(?:in|of|at|ka|ki|ke|for))?\s*([a-zA-Z\s]{2,28})?"""
    )

    private val CURRENCY_REGEX = Regex(
        """(?i)(\d+(?:\.\d+)?)\s*(usd|dollar|dollars|inr|rupee|rupees|rs|eur|euro|euros|gbp|pound|pounds|aed|dirham|sar|riyal|jpy|yen|aud|cad|sgd)\s*(?:to|in|into|me|mein|=|kitna|kitne)\s*(usd|dollar|dollars|inr|rupee|rupees|rs|eur|euro|euros|gbp|pound|pounds|aed|dirham|sar|riyal|jpy|yen|aud|cad|sgd)"""
    )

    private val GST_REGEX = Regex(
        """(?i)(\d+(?:\.\d+)?)\s*(?:\+|plus|with|me|mein)?\s*(\d+(?:\.\d+)?)\s*%\s*gst"""
    )

    private val PURE_MATH_REGEX = Regex(
        """(?i)^(?:calc|calculate|solve|=|hisab|math)?\s*([\d\s+\-*/().^%]+)$"""
    )

    suspend fun fetchLiveWeather(cityQuery: String): LiveWeatherInfo? = withContext(Dispatchers.IO) {
        val cleaned = cityQuery.trim()
            .replace(Regex("""(?i)\b(ka|ki|ke|kya|hai|batao|bata|please|today|aaj|now|abhi|live|weather|mausam|in|of|for)\b"""), "")
            .trim()
            .ifBlank { "Delhi" }
        try {
            val encoded = URLEncoder.encode(cleaned, "UTF-8")
            val geoJson = httpGetJson("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json")
                ?: return@withContext null
            val results = geoJson.optJSONArray("results") ?: return@withContext null
            if (results.length() == 0) return@withContext null
            val loc = results.getJSONObject(0)
            val lat = loc.optDouble("latitude", Double.NaN)
            val lon = loc.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) return@withContext null
            val name = loc.optString("name", cleaned)
            val country = loc.optString("country", "")

            val weatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m"
            val wJson = httpGetJson(weatherUrl) ?: return@withContext null
            val cur = wJson.optJSONObject("current") ?: return@withContext null
            val code = cur.optInt("weather_code", -1)

            LiveWeatherInfo(
                city = name,
                country = country,
                tempC = cur.optDouble("temperature_2m", 0.0),
                feelsLikeC = cur.optDouble("apparent_temperature", 0.0),
                humidityPercent = cur.optInt("relative_humidity_2m", 0),
                windKmh = cur.optDouble("wind_speed_10m", 0.0),
                condition = weatherCodeToLabel(code)
            )
        } catch (e: Exception) {
            Log.w(TAG, "fetchLiveWeather failed for '$cleaned'", e)
            null
        }
    }

    suspend fun convertLiveCurrency(
        amount: Double,
        fromCurrency: String,
        toCurrency: String
    ): LiveCurrencyResult? = withContext(Dispatchers.IO) {
        val from = normalizeCurrencyCode(fromCurrency)
        val to = normalizeCurrencyCode(toCurrency)
        if (from == to) {
            return@withContext LiveCurrencyResult(amount, from, to, amount, 1.0, "Live")
        }
        try {
            val url = "https://api.frankfurter.app/latest?amount=${amount}&from=$from&to=$to"
            val json = httpGetJson(url) ?: return@withContext null
            val rates = json.optJSONObject("rates") ?: return@withContext null
            val converted = rates.optDouble(to, Double.NaN)
            if (converted.isNaN()) return@withContext null
            val date = json.optString("date", "Live")
            val unitRate = if (amount != 0.0) converted / amount else 0.0
            LiveCurrencyResult(amount, from, to, converted, unitRate, date)
        } catch (e: Exception) {
            Log.w(TAG, "convertLiveCurrency failed $from->$to", e)
            null
        }
    }

    suspend fun fetchWikiQuickSummary(query: String): String? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext null
        try {
            val encoded = URLEncoder.encode(trimmed.replace(" ", "_"), "UTF-8")
            val json = httpGetJson("https://en.wikipedia.org/api/rest_v1/page/summary/$encoded")
                ?: return@withContext null
            json.optString("extract").takeIf { it.isNotBlank() }?.take(360)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Automatically detects live weather, currency, GST, or math requests in any
     * incoming WhatsApp message or AI Lab prompt and returns verified real-time facts
     * to inject directly into Gemini's prompt context.
     */
    suspend fun detectAndFetchLiveFacts(messageText: String): String? {
        val text = messageText.trim()
        if (text.isBlank()) return null

        // 1. Offline GST calculation (instant)
        GST_REGEX.find(text)?.let { m ->
            val base = m.groupValues[1].toDoubleOrNull()
            val rate = m.groupValues[2].toDoubleOrNull()
            if (base != null && rate != null) {
                val gst = base * rate / 100.0
                val total = base + gst
                return "VERIFIED MATH (Exact): Base ${formatSmartNumber(base)} + ${formatSmartNumber(rate)}% GST (${formatSmartNumber(gst)}) = ${formatSmartNumber(total)}."
            }
        }

        // 2. Offline exact math expression
        val lower = text.lowercase(Locale.ROOT)
        if (text.any { it in "+-*/^" } && text.any { it.isDigit() }) {
            val mathMatch = PURE_MATH_REGEX.find(text)
            if (mathMatch != null) {
                val expr = mathMatch.groupValues[1].trim()
                val res = evaluateMathExpression(expr)
                if (res != null && !res.isNaN() && !res.isInfinite()) {
                    return "VERIFIED MATH (Exact): $expr = ${formatSmartNumber(res)}."
                }
            }
        }

        // 3. Live currency conversion
        CURRENCY_REGEX.find(text)?.let { m ->
            val amt = m.groupValues[1].toDoubleOrNull() ?: 1.0
            val from = m.groupValues[2]
            val to = m.groupValues[3]
            val live = convertLiveCurrency(amt, from, to)
            if (live != null) {
                return "VERIFIED LIVE EXCHANGE RATE (${live.date}): ${formatSmartNumber(live.amount)} ${live.from} = ${formatSmartNumber(live.converted)} ${live.to} (1 ${live.from} = ${String.format(Locale.US, "%.4f", live.rate)} ${live.to})."
            }
        }

        // 4. Live weather lookup
        if (lower.contains("weather") || lower.contains("mausam") || lower.contains("temperature") || lower.contains("barish")) {
            val extractedCity = extractCityForWeather(text)
            if (extractedCity.isNotBlank()) {
                val w = fetchLiveWeather(extractedCity)
                if (w != null) {
                    return "VERIFIED LIVE WEATHER (${w.city}, ${w.country}): ${String.format(Locale.US, "%.1f", w.tempC)}°C (Feels like ${String.format(Locale.US, "%.1f", w.feelsLikeC)}°C), ${w.condition}, Humidity ${w.humidityPercent}%, Wind ${String.format(Locale.US, "%.1f", w.windKmh)} km/h."
                }
            }
        }

        return null
    }

    private fun extractCityForWeather(text: String): String {
        val beforeKa = Regex("""(?i)([a-zA-Z\s]{2,24})\s+(?:ka|ki|ke)\s+(?:weather|mausam|temperature|temp|barish)""").find(text)
        if (beforeKa != null) {
            return beforeKa.groupValues[1]
                .replace(Regex("""(?i)\b(aaj|abhi|bhai|please|tell|me|what|is|the)\b"""), "")
                .trim()
        }
        val after = WEATHER_REGEX.find(text)?.groupValues?.getOrNull(1).orEmpty().trim()
        return after.ifBlank { "Delhi" }
    }

    fun evaluateMathExpression(raw: String): Double? {
        val cleaned = raw.replace("×", "*").replace("÷", "/").replace(" ", "")
        if (cleaned.isBlank() || cleaned.length > 80) return null
        return try {
            val parser = SimpleMathParser(cleaned)
            val result = parser.parse()
            if (parser.pos == cleaned.length && !result.isNaN() && !result.isInfinite()) result else null
        } catch (_: Exception) {
            null
        }
    }

    fun openSystemAlarm(context: Context, hour: Int, minute: Int, message: String) {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, message.ifBlank { "ROOTX WA AI Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "Clock app not available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun openCalendarEvent(context: Context, title: String, notes: String) {
        val startMs = System.currentTimeMillis() + 3_600_000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title.ifBlank { "Reminder" })
            putExtra(CalendarContract.Events.DESCRIPTION, notes)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMs + 3_600_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "Calendar app not available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareTextToWhatsAppOrChooser(context: Context, text: String) {
        val base = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(base, "Share via WhatsApp / Apps").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }.onFailure {
            Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
        }
    }

    private fun normalizeCurrencyCode(raw: String): String = when (raw.trim().lowercase(Locale.ROOT)) {
        "dollar", "dollars", "usd" -> "USD"
        "rupee", "rupees", "rs", "inr" -> "INR"
        "euro", "euros", "eur" -> "EUR"
        "pound", "pounds", "gbp" -> "GBP"
        "dirham", "aed" -> "AED"
        "riyal", "sar" -> "SAR"
        "yen", "jpy" -> "JPY"
        "aud" -> "AUD"
        "cad" -> "CAD"
        "sgd" -> "SGD"
        else -> raw.uppercase(Locale.ROOT).take(3)
    }

    private fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75 -> "Snowfall"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Moderate"
    }

    private fun httpGetJson(urlString: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_500
                readTimeout = 4_500
                setRequestProperty("User-Agent", "ROOTX-WA-AI/1.0 (Android)")
            }
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body)
            } else null
        } finally {
            conn?.disconnect()
        }
    }
}

fun formatSmartNumber(value: Double): String {
    return if (abs(value - value.toLong().toDouble()) < 1e-6) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}

private class SimpleMathParser(private val input: String) {
    var pos: Int = 0

    fun parse(): Double = parseExpression()

    private fun parseExpression(): Double {
        var x = parseTerm()
        while (pos < input.length) {
            when (input[pos]) {
                '+' -> { pos++; x += parseTerm() }
                '-' -> { pos++; x -= parseTerm() }
                else -> return x
            }
        }
        return x
    }

    private fun parseTerm(): Double {
        var x = parseFactor()
        while (pos < input.length) {
            when (input[pos]) {
                '*' -> { pos++; x *= parseFactor() }
                '/' -> { pos++; x /= parseFactor() }
                else -> return x
            }
        }
        return x
    }

    private fun parseFactor(): Double {
        if (pos < input.length && input[pos] == '+') { pos++; return parseFactor() }
        if (pos < input.length && input[pos] == '-') { pos++; return -parseFactor() }
        val start = pos
        var x: Double
        if (pos < input.length && input[pos] == '(') {
            pos++
            x = parseExpression()
            if (pos < input.length && input[pos] == ')') pos++
        } else {
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) pos++
            if (start == pos) return Double.NaN
            x = input.substring(start, pos).toDoubleOrNull() ?: return Double.NaN
        }
        if (pos < input.length && input[pos] == '%') {
            pos++
            x /= 100.0
        }
        if (pos < input.length && input[pos] == '^') {
            pos++
            x = Math.pow(x, parseFactor())
        }
        return x
    }
}
