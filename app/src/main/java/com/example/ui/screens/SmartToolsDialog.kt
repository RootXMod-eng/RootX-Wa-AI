package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ai.LiveCurrencyResult
import com.example.ai.LiveWeatherInfo
import com.example.ai.SmartToolsEngine
import com.example.ai.formatSmartNumber
import com.example.ui.theme.RootxTheme
import kotlinx.coroutines.launch
import java.util.Locale

private enum class SmartToolTab(val label: String, val icon: ImageVector) {
    WEATHER("Weather", Icons.Rounded.WbSunny),
    CURRENCY("Currency", Icons.Rounded.CurrencyExchange),
    CALC("Math & GST", Icons.Rounded.Calculate),
    ACTIONS("Actions", Icons.Rounded.Alarm)
}

/**
 * Real All-in-One Smart AI Tools Studio Dialog:
 * - Live Weather (Open-Meteo, no API key)
 * - Live Currency Converter (Frankfurter ECB rates, no API key)
 * - Instant Offline Math + GST + Discount Calculator
 * - Real Alarm & Calendar Event Actions (zero dangerous permissions)
 */
@Composable
fun SmartToolsDialog(
    onDismiss: () -> Unit,
    onAskInAiLab: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(SmartToolTab.WEATHER) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 14.dp,
            border = BorderStroke(1.2.dp, RootxTheme.extended.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RootxTheme.extended.aiCyanContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Widgets,
                                contentDescription = null,
                                tint = RootxTheme.extended.aiCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Live AI Power Tools",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Real-time APIs & instant actions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("smart_tools_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Smart Tools"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmartToolTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        FilterChip(
                            selected = selected,
                            onClick = { activeTab = tab },
                            leadingIcon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RootxTheme.extended.aiCyanContainer,
                                selectedLabelColor = RootxTheme.extended.aiCyan,
                                selectedLeadingIconColor = RootxTheme.extended.aiCyan
                            ),
                            modifier = Modifier.testTag("smart_tool_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                when (activeTab) {
                    SmartToolTab.WEATHER -> WeatherToolPanel(
                        onShare = { SmartToolsEngine.shareTextToWhatsAppOrChooser(context, it) },
                        onAskAi = { q ->
                            onDismiss()
                            onAskInAiLab(q)
                        },
                        launchFetch = { city, cb ->
                            scope.launch { cb(SmartToolsEngine.fetchLiveWeather(city)) }
                        }
                    )
                    SmartToolTab.CURRENCY -> CurrencyToolPanel(
                        onShare = { SmartToolsEngine.shareTextToWhatsAppOrChooser(context, it) },
                        launchConvert = { amt, from, to, cb ->
                            scope.launch { cb(SmartToolsEngine.convertLiveCurrency(amt, from, to)) }
                        }
                    )
                    SmartToolTab.CALC -> CalcGstToolPanel(
                        onShare = { SmartToolsEngine.shareTextToWhatsAppOrChooser(context, it) }
                    )
                    SmartToolTab.ACTIONS -> SystemActionsPanel(
                        onSetAlarm = { h, m, msg -> SmartToolsEngine.openSystemAlarm(context, h, m, msg) },
                        onAddCalendar = { title, note -> SmartToolsEngine.openCalendarEvent(context, title, note) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherToolPanel(
    onShare: (String) -> Unit,
    onAskAi: (String) -> Unit,
    launchFetch: (String, (LiveWeatherInfo?) -> Unit) -> Unit
) {
    var cityDraft by remember { mutableStateOf("Delhi") }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<LiveWeatherInfo?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val presets = listOf("Delhi", "Mumbai", "Jaipur", "Lucknow", "Bengaluru", "Kolkata")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = cityDraft,
            onValueChange = { cityDraft = it },
            label = { Text("City Name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("weather_city_input")
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { city ->
                FilterChip(
                    selected = cityDraft.equals(city, ignoreCase = true),
                    onClick = { cityDraft = city },
                    label = { Text(city, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Button(
            onClick = {
                loading = true
                errorMsg = null
                launchFetch(cityDraft) { info ->
                    loading = false
                    if (info != null) result = info else errorMsg = "City not found or internet unavailable."
                }
            },
            enabled = !loading && cityDraft.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RootxTheme.extended.aiCyan, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fetch_live_weather_button")
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text("Check Live Weather")
        }
        errorMsg?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        result?.let { info ->
            ToolResultCard(
                text = info.toShareText(),
                onShare = { onShare(info.toShareText()) }
            )
            OutlinedButton(
                onClick = { onAskAi("${info.city} ka live weather aur travel tips batao") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ask AI Lab for Travel Advice")
            }
        }
    }
}

@Composable
private fun CurrencyToolPanel(
    onShare: (String) -> Unit,
    launchConvert: (Double, String, String, (LiveCurrencyResult?) -> Unit) -> Unit
) {
    var amountDraft by remember { mutableStateOf("100") }
    var fromCur by remember { mutableStateOf("USD") }
    var toCur by remember { mutableStateOf("INR") }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<LiveCurrencyResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = amountDraft,
            onValueChange = { amountDraft = it },
            label = { Text("Amount") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("currency_amount_input")
        )
        Text("From", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SmartToolsEngine.SUPPORTED_CURRENCIES.forEach { cur ->
                FilterChip(
                    selected = fromCur == cur,
                    onClick = { fromCur = cur },
                    label = { Text(cur, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Text("To", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SmartToolsEngine.SUPPORTED_CURRENCIES.forEach { cur ->
                FilterChip(
                    selected = toCur == cur,
                    onClick = { toCur = cur },
                    label = { Text(cur, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Button(
            onClick = {
                val amt = amountDraft.trim().toDoubleOrNull()
                if (amt == null) {
                    errorMsg = "Enter a valid number."
                    return@Button
                }
                loading = true
                errorMsg = null
                launchConvert(amt, fromCur, toCur) { res ->
                    loading = false
                    if (res != null) result = res else errorMsg = "Unable to fetch live rate."
                }
            },
            enabled = !loading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RootxTheme.extended.whatsappAccent, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("convert_live_currency_button")
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text("Convert Live ($fromCur → $toCur)")
        }
        errorMsg?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        result?.let { res ->
            ToolResultCard(
                text = res.toShareText(),
                onShare = { onShare(res.toShareText()) }
            )
        }
    }
}

@Composable
private fun CalcGstToolPanel(
    onShare: (String) -> Unit
) {
    var exprDraft by remember { mutableStateOf("2500") }
    var outputText by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = exprDraft,
            onValueChange = { exprDraft = it },
            label = { Text("Expression or Base Amount") },
            placeholder = { Text("e.g. (450 * 12) + 500") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calc_expr_input")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val v = SmartToolsEngine.evaluateMathExpression(exprDraft)
                    outputText = if (v != null) "🧮 Result: $exprDraft = ${formatSmartNumber(v)}" else "Invalid expression"
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("calc_solve_button")
            ) {
                Text("Solve")
            }
            OutlinedButton(
                onClick = {
                    val base = SmartToolsEngine.evaluateMathExpression(exprDraft)
                    outputText = if (base != null) {
                        val gst = base * 0.18
                        "🧾 GST +18%\nBase: ₹${formatSmartNumber(base)}\nGST: ₹${formatSmartNumber(gst)}\nTotal: ₹${formatSmartNumber(base + gst)}"
                    } else "Enter valid amount"
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("+18% GST")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val total = SmartToolsEngine.evaluateMathExpression(exprDraft)
                    outputText = if (total != null) {
                        val base = total / 1.18
                        "🧾 Remove 18% GST\nTotal: ₹${formatSmartNumber(total)}\nBase: ₹${formatSmartNumber(base)}\nGST: ₹${formatSmartNumber(total - base)}"
                    } else "Enter valid amount"
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("-18% GST")
            }
            OutlinedButton(
                onClick = {
                    val price = SmartToolsEngine.evaluateMathExpression(exprDraft)
                    outputText = if (price != null) {
                        val disc = price * 0.10
                        "🏷 10% Discount\nOriginal: ₹${formatSmartNumber(price)}\nSave: ₹${formatSmartNumber(disc)}\nFinal: ₹${formatSmartNumber(price - disc)}"
                    } else "Enter valid amount"
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("10% OFF")
            }
        }
        outputText?.let { text ->
            ToolResultCard(text = text, onShare = { onShare(text) })
        }
    }
}

@Composable
private fun SystemActionsPanel(
    onSetAlarm: (hour: Int, minute: Int, label: String) -> Unit,
    onAddCalendar: (title: String, note: String) -> Unit
) {
    var titleDraft by remember { mutableStateOf("Client Follow-up") }
    var hour by remember { mutableIntStateOf(9) }
    var minute by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Zero-permission native Android shortcuts — seedha Alarm ya Calendar event banayein.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = titleDraft,
            onValueChange = { titleDraft = it },
            label = { Text("Reminder / Event Title") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("action_title_input")
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(7 to 0, 9 to 0, 14 to 0, 18 to 30, 21 to 0).forEach { (h, m) ->
                val label = String.format(Locale.ENGLISH, "%02d:%02d", h, m)
                FilterChip(
                    selected = hour == h && minute == m,
                    onClick = { hour = h; minute = m },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Button(
            onClick = { onSetAlarm(hour, minute, titleDraft) },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RootxTheme.extended.aiCyan, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("action_set_alarm_button")
        ) {
            Icon(imageVector = Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Set Alarm (${String.format(Locale.ENGLISH, "%02d:%02d", hour, minute)})")
        }
        OutlinedButton(
            onClick = { onAddCalendar(titleDraft, "Created with ROOTX WA AI") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("action_add_calendar_button")
        ) {
            Icon(imageVector = Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add Calendar Reminder")
        }
    }
}

@Composable
private fun ToolResultCard(
    text: String,
    onShare: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = RootxTheme.extended.aiCyanContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, RootxTheme.extended.aiCyan.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("smart_tool_share_result_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share result to WhatsApp",
                        tint = RootxTheme.extended.aiCyan
                    )
                }
            }
        }
    }
}
