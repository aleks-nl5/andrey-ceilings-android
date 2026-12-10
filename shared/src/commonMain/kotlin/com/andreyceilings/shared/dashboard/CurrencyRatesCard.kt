package com.andreyceilings.shared.dashboard

import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.localization.LocalRegionalFormat
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Identical monobank card for Android, Windows and the future iOS host. */
@Composable
fun CurrencyRatesCard(
    state: CurrencyRatesUiState,
    onRefresh: (() -> Unit)?,
    onMonobank: (() -> Unit)?,
    onMessageTimeout: ((Long) -> Unit)?,
    formatDate: (Long) -> String,
    modifier: Modifier = Modifier
) {
    // Restart the timer for each notification, even when the wording repeats.
    // Compose cancels this effect if the card leaves the screen or message changes.
    LaunchedEffect(state.message, state.messageVersion, onMessageTimeout != null) {
        if (state.message != null && onMessageTimeout != null) {
            delay(5_000L)
            onMessageTimeout(state.messageVersion)
        }
    }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val refreshEnabled = onRefresh != null && state.canRefresh
    val refreshLabel = when {
        state.loading -> "…"
        state.remainingMillis > 0L -> stringResource(Res.string.rate_minutes, (state.remainingMillis + 59_999L) / 60_000L)
        else -> stringResource(Res.string.rate_refresh)
    }
    val snapshot = state.snapshot
    val region = LocalRegionalFormat.current

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.rate_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(12.dp))
                val badgeBackground = if (isDark) Color.White else Color.Black
                val badgeForeground = if (isDark) Color.Black else Color.White
                Box(
                    Modifier.height(19.dp)
                        .clip(CircleShape)
                        .background(badgeBackground, CircleShape)
                        .clickable(enabled = onMonobank != null) { onMonobank?.invoke() }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "monobank",
                        color = badgeForeground,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.weight(1f))
                val refreshBackground = if (isDark)
                    Color.White.copy(alpha = if (refreshEnabled) 0.14f else 0.07f)
                else
                    Color.Black.copy(alpha = if (refreshEnabled) 0.08f else 0.04f)
                Surface(
                    modifier = Modifier.height(25.dp).clip(CircleShape)
                        .clickable(enabled = refreshEnabled) { onRefresh?.invoke() },
                    shape = CircleShape,
                    color = refreshBackground,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = stringResource(Res.string.rate_refresh_action),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(refreshLabel, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.rate_currency), Modifier.weight(1.35f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(Res.string.rate_buy), Modifier.weight(1f), textAlign = TextAlign.End,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(Res.string.rate_sell), Modifier.weight(1f), textAlign = TextAlign.End,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Always reserve the same three rows, including a genuinely empty cache.
            // Network refresh keeps the last snapshot; missing pairs display a dash.
            currencyRateSlots(snapshot).forEach { (title, rate) ->
                    val symbol = when (title) {
                        "USD" -> "$"
                        "EUR" -> "€"
                        else -> "€/$"
                    }
                    val hue = when (title) {
                        "USD" -> Color(0xFF16834A)
                        "EUR" -> Color(0xFF2878D0)
                        else -> Color(0xFF4F46E5)
                    }
                    val symbolColor = when (title) {
                        "USD" -> if (isDark) Color(0xFF75D9A1) else Color(0xFF0D693A)
                        "EUR" -> if (isDark) Color(0xFF8CC4FF) else Color(0xFF155FA8)
                        else -> if (isDark) Color(0xFFB8B0FF) else Color(0xFF3D36A8)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(29.dp).background(
                                hue.copy(alpha = 0.184f)
                                    .compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh),
                                CircleShape
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                symbol, color = symbolColor, fontWeight = FontWeight.Bold,
                                fontSize = if (symbol.length > 1) 9.sp else 16.sp
                            )
                        }
                        Spacer(Modifier.width(7.dp))
                        Text(
                            title, Modifier.weight(1.35f),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            rate?.let { formatCurrencyRate(it.buy, title == "EUR/USD", region) } ?: "—",
                            Modifier.weight(1f), textAlign = TextAlign.End,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold, fontSize = 13.sp
                        )
                        Text(
                            rate?.let { formatCurrencyRate(it.sell, title == "EUR/USD", region) } ?: "—",
                            Modifier.weight(1f), textAlign = TextAlign.End,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold, fontSize = 13.sp
                        )
                    }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Dates and transient feedback share one two-line footer instead of
            // inserting/removing a message row and moving the rest of the dashboard.
            val message = state.message
            val status = when {
                message == CurrencyRatesMessage.FETCH_FAILED && snapshot == null ->
                    stringResource(Res.string.rate_unavailable)
                message != null -> stringResource(when (message) {
                    CurrencyRatesMessage.FETCH_FAILED -> Res.string.rate_message_fetch_failed
                    CurrencyRatesMessage.CACHE_FAILED -> Res.string.rate_message_cache_failed
                    CurrencyRatesMessage.UPDATED -> Res.string.rate_message_updated
                    CurrencyRatesMessage.UNCHANGED -> Res.string.rate_message_unchanged
                })
                snapshot == null && state.loading -> stringResource(Res.string.rate_loading)
                snapshot == null -> stringResource(Res.string.rate_unavailable)
                else -> null
            }
            if (status != null) {
                Text(status, Modifier.fillMaxWidth(), minLines = 2,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val latestRateDate = snapshot?.rows?.maxOfOrNull { it.setAtSeconds }
                val installed = stringResource(Res.string.rate_set_at, if (latestRateDate != null && latestRateDate > 0L)
                    formatDate(latestRateDate * 1000L) else "—")
                val updated = stringResource(Res.string.rate_updated_at, if (snapshot != null) formatDate(snapshot.fetchedAtMillis) else "—")
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                    if (maxWidth < (if (region.twelveHourClock) 340 else 280).dp * fontScale) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(installed, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(updated, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(installed, Modifier.weight(1f), minLines = 2,
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(updated, Modifier.weight(1f), minLines = 2,
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End)
                        }
                    }
                }
            }
        }
    }
}
