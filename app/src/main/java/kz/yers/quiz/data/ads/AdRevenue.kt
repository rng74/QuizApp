package kz.yers.quiz.data.ads

import androidx.compose.ui.unit.coerceIn
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** What one ad impression earned, as reported by the SDK's impression-level revenue data. */
data class AdRevenue(
    val usd: Double?,
    val precision: String?,
    val network: String?,
)

/**
 * Parses `ImpressionData.rawData`. The amount comes as a string ("0.00136") and any field may be
 * missing depending on the network, so everything here is optional.
 */
fun parseAdRevenue(rawData: String?): AdRevenue {
    val json =
        rawData?.let { runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull() }
            ?: return AdRevenue(null, null, null)
    return AdRevenue(
        usd = json.text("revenueUSD")?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 },
        precision = json.text("precision"),
        network = runCatching { json.getAsJsonObject("network") }.getOrNull()?.text("name"),
    )
}

private fun JsonObject.text(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

private const val FIRST_RETRY_MS = 30_000L
private const val MAX_RETRY_MS = 10 * 60_000L

/** Pause before reloading an ad after [failures] failed loads in a row: 30 s, doubling, max 10 min. */
fun adRetryDelayMs(failures: Int): Long =
    (FIRST_RETRY_MS shl (failures - 1).coerceIn(0, 10)).coerceAtMost(MAX_RETRY_MS)
