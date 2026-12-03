package com.lucy.app.data.currency

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection

sealed interface ExchangeRateNetworkResponse<out T> {
    data class Success<T>(val data: T) : ExchangeRateNetworkResponse<T>
    data class HttpError(
        val statusCode: Int,
        val message: String,
        val unsupportedPair: Boolean = false,
    ) : ExchangeRateNetworkResponse<Nothing>

    data class NetworkFailure(
        val message: String,
        val isTimeoutOrOffline: Boolean,
    ) : ExchangeRateNetworkResponse<Nothing>

    data class InvalidPayload(val message: String) : ExchangeRateNetworkResponse<Nothing>
}

interface ExchangeRateNetworkClient {
    suspend fun fetchLatestFromOpenErApi(
        baseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot>

    suspend fun fetchLatestFromFrankfurter(
        baseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot>

    suspend fun fetchHistoryFromFrankfurter(
        baseCurrency: String,
        targetCurrency: String,
        startDateIso: String,
        endDateIso: String,
    ): ExchangeRateNetworkResponse<List<HistoricalRatePoint>>
}

object ExchangeRateJsonParser {
    private val ISO_CODE_REGEX = Regex("""^[A-Z]{3}$""")
    private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val NUMERIC_LITERAL_REGEX = Regex("""^[+]?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?$""")

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    fun parseOpenErApiJson(
        rawJson: String,
        expectedBaseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> {
        val cleanExpected = expectedBaseCurrency.trim().uppercase(Locale.US)
        val root = parseJsonObject(rawJson)
            ?: return ExchangeRateNetworkResponse.InvalidPayload("ExchangeRate-API response was not valid JSON.")

        val resultStatus = root.stringOrNull("result")?.lowercase(Locale.US)
        if (resultStatus == "error") {
            val errorType = root.stringOrNull("error-type") ?: "unknown-error"
            return ExchangeRateNetworkResponse.HttpError(
                statusCode = 400,
                message = "ExchangeRate-API error: $errorType",
                unsupportedPair = errorType == "unsupported-code",
            )
        }
        if (resultStatus != "success") {
            return ExchangeRateNetworkResponse.InvalidPayload("ExchangeRate-API response missing success status.")
        }

        val reportedBase = root.stringOrNull("base_code")?.trim()?.uppercase(Locale.US)
        if (reportedBase == null || !ISO_CODE_REGEX.matches(reportedBase) || reportedBase != cleanExpected) {
            return ExchangeRateNetworkResponse.InvalidPayload("ExchangeRate-API base currency mismatch.")
        }

        val ratesObj = root["rates"] as? JsonObject
            ?: return ExchangeRateNetworkResponse.InvalidPayload("ExchangeRate-API response missing rates table.")
        val parsedRates = extractRateMap(reportedBase, ratesObj)
        if (parsedRates.size <= 1) {
            return ExchangeRateNetworkResponse.InvalidPayload("ExchangeRate-API returned no valid conversion rates.")
        }

        val updatedUnixSec = root.longOrNull("time_last_update_unix")
        val nextUpdateUnixSec = root.longOrNull("time_next_update_unix")

        return ExchangeRateNetworkResponse.Success(
            CachedExchangeRateSnapshot(
                baseCurrency = reportedBase,
                rates = parsedRates,
                providerName = OPEN_ER_PROVIDER_NAME,
                providerAttributionUrl = OPEN_ER_ATTRIBUTION_URL,
                providerUpdatedAtMs = updatedUnixSec?.let { it * 1000L },
                fetchedAtMs = fetchedAtMs,
                nextUpdateAtMs = nextUpdateUnixSec?.let { it * 1000L },
            ),
        )
    }

    fun parseFrankfurterLatestJson(
        rawJson: String,
        expectedBaseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> {
        val cleanExpected = expectedBaseCurrency.trim().uppercase(Locale.US)
        val root = parseJsonObject(rawJson)
            ?: return ExchangeRateNetworkResponse.InvalidPayload("Frankfurter response was not valid JSON.")

        val reportedBase = root.stringOrNull("base")?.trim()?.uppercase(Locale.US)
        if (reportedBase == null || !ISO_CODE_REGEX.matches(reportedBase) || reportedBase != cleanExpected) {
            return ExchangeRateNetworkResponse.InvalidPayload("Frankfurter base currency mismatch.")
        }

        val dateIso = root.stringOrNull("date")?.trim()
        val ratesObj = root["rates"] as? JsonObject
            ?: return ExchangeRateNetworkResponse.InvalidPayload("Frankfurter response missing rates table.")
        val parsedRates = extractRateMap(reportedBase, ratesObj)
        if (parsedRates.size <= 1) {
            return ExchangeRateNetworkResponse.InvalidPayload("Frankfurter returned no valid conversion rates.")
        }

        return ExchangeRateNetworkResponse.Success(
            CachedExchangeRateSnapshot(
                baseCurrency = reportedBase,
                rates = parsedRates,
                providerName = FRANKFURTER_PROVIDER_NAME,
                providerAttributionUrl = FRANKFURTER_ATTRIBUTION_URL,
                providerUpdatedAtMs = parseUtcIsoDateToMs(dateIso),
                fetchedAtMs = fetchedAtMs,
                nextUpdateAtMs = null,
            ),
        )
    }

    fun parseFrankfurterHistoryJson(
        rawJson: String,
        targetCurrency: String,
    ): ExchangeRateNetworkResponse<List<HistoricalRatePoint>> {
        val cleanTarget = targetCurrency.trim().uppercase(Locale.US)
        val root = parseJsonObject(rawJson)
            ?: return ExchangeRateNetworkResponse.InvalidPayload("Frankfurter history response was not valid JSON.")

        val ratesByDate = root["rates"] as? JsonObject
            ?: return ExchangeRateNetworkResponse.InvalidPayload("Frankfurter history response missing rates.")

        val points = ratesByDate.entries
            .mapNotNull { (dateKey, dayValue) ->
                val cleanDate = dateKey.trim()
                if (!ISO_DATE_REGEX.matches(cleanDate)) return@mapNotNull null
                val dayObj = dayValue as? JsonObject ?: return@mapNotNull null
                val rateDecimal = parseJsonRateDecimal(dayObj[cleanTarget]) ?: return@mapNotNull null
                HistoricalRatePoint(dateIso = cleanDate, rateDecimal = rateDecimal)
            }
            .sortedBy { it.dateIso }

        if (points.isEmpty()) {
            return ExchangeRateNetworkResponse.InvalidPayload(
                "No historical rate data points were available for $cleanTarget.",
            )
        }

        return ExchangeRateNetworkResponse.Success(points)
    }

    private fun parseJsonObject(rawJson: String): JsonObject? =
        runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()

    private fun extractRateMap(baseCurrency: String, ratesObj: JsonObject): Map<String, String> {
        val map = linkedMapOf<String, String>()
        map[baseCurrency] = "1"
        ratesObj.entries.forEach { (rawCode, value) ->
            val code = rawCode.trim().uppercase(Locale.US)
            if (ISO_CODE_REGEX.matches(code)) {
                val decimal = parseJsonRateDecimal(value)
                if (decimal != null) {
                    map[code] = decimal
                }
            }
        }
        return map
    }

    private fun parseJsonRateDecimal(element: JsonElement?): String? {
        val primitive = element as? JsonPrimitive ?: return null
        if (primitive.isString) return null
        val content = primitive.content.trim()
        if (!NUMERIC_LITERAL_REGEX.matches(content)) return null
        val bd = runCatching { BigDecimal(content) }.getOrNull() ?: return null
        if (bd <= BigDecimal.ZERO) return null
        return bd.stripTrailingZeros().toPlainString().let { if (it == "-0") "0" else it }
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return if (primitive.isString) primitive.content else null
    }

    private fun JsonObject.longOrNull(key: String): Long? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        if (primitive.isString) return null
        return primitive.content.trim().toLongOrNull()
    }

    private fun parseUtcIsoDateToMs(dateIso: String?): Long? {
        if (dateIso == null || !ISO_DATE_REGEX.matches(dateIso)) return null
        return runCatching {
            val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            formatter.parse(dateIso)?.time
        }.getOrNull()
    }

    const val OPEN_ER_PROVIDER_NAME = "ExchangeRate-API"
    const val OPEN_ER_ATTRIBUTION_URL = "https://www.exchangerate-api.com"
    const val FRANKFURTER_PROVIDER_NAME = "Frankfurter (ECB)"
    const val FRANKFURTER_ATTRIBUTION_URL = "https://frankfurter.dev"
}

@Singleton
class HttpsExchangeRateNetworkClient @Inject constructor() : ExchangeRateNetworkClient {

    override suspend fun fetchLatestFromOpenErApi(
        baseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> {
        val cleanBase = normalizeAndValidateIsoCode(baseCurrency)
            ?: return ExchangeRateNetworkResponse.InvalidPayload("Invalid base currency code.")
        val url = "https://open.er-api.com/v6/latest/$cleanBase"
        return when (val bodyRes = fetchBoundedHttpsBody(url)) {
            is ExchangeRateNetworkResponse.Success ->
                ExchangeRateJsonParser.parseOpenErApiJson(bodyRes.data, cleanBase, fetchedAtMs)
            is ExchangeRateNetworkResponse.HttpError -> bodyRes
            is ExchangeRateNetworkResponse.NetworkFailure -> bodyRes
            is ExchangeRateNetworkResponse.InvalidPayload -> bodyRes
        }
    }

    override suspend fun fetchLatestFromFrankfurter(
        baseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> {
        val cleanBase = normalizeAndValidateIsoCode(baseCurrency)
            ?: return ExchangeRateNetworkResponse.InvalidPayload("Invalid base currency code.")
        val url = "https://api.frankfurter.dev/v1/latest?base=$cleanBase"
        return when (val bodyRes = fetchBoundedHttpsBody(url)) {
            is ExchangeRateNetworkResponse.Success ->
                ExchangeRateJsonParser.parseFrankfurterLatestJson(bodyRes.data, cleanBase, fetchedAtMs)
            is ExchangeRateNetworkResponse.HttpError -> bodyRes
            is ExchangeRateNetworkResponse.NetworkFailure -> bodyRes
            is ExchangeRateNetworkResponse.InvalidPayload -> bodyRes
        }
    }

    override suspend fun fetchHistoryFromFrankfurter(
        baseCurrency: String,
        targetCurrency: String,
        startDateIso: String,
        endDateIso: String,
    ): ExchangeRateNetworkResponse<List<HistoricalRatePoint>> {
        val cleanBase = normalizeAndValidateIsoCode(baseCurrency)
            ?: return ExchangeRateNetworkResponse.InvalidPayload("Invalid base currency code.")
        val cleanTarget = normalizeAndValidateIsoCode(targetCurrency)
            ?: return ExchangeRateNetworkResponse.InvalidPayload("Invalid target currency code.")
        if (!ISO_DATE_REGEX.matches(startDateIso) || !ISO_DATE_REGEX.matches(endDateIso)) {
            return ExchangeRateNetworkResponse.InvalidPayload("Invalid date range for historical rates.")
        }
        val url = "https://api.frankfurter.dev/v1/$startDateIso..$endDateIso?base=$cleanBase&symbols=$cleanTarget"
        return when (val bodyRes = fetchBoundedHttpsBody(url)) {
            is ExchangeRateNetworkResponse.Success ->
                ExchangeRateJsonParser.parseFrankfurterHistoryJson(bodyRes.data, cleanTarget)
            is ExchangeRateNetworkResponse.HttpError -> bodyRes
            is ExchangeRateNetworkResponse.NetworkFailure -> bodyRes
            is ExchangeRateNetworkResponse.InvalidPayload -> bodyRes
        }
    }

    private suspend fun fetchBoundedHttpsBody(rawUrl: String): ExchangeRateNetworkResponse<String> =
        withContext(Dispatchers.IO) {
            var connection: HttpsURLConnection? = null
            try {
                val parsedUrl = URL(rawUrl)
                if (!parsedUrl.protocol.equals("https", ignoreCase = true) ||
                    parsedUrl.host.lowercase(Locale.US) !in ALLOWED_HOSTS
                ) {
                    return@withContext ExchangeRateNetworkResponse.InvalidPayload(
                        "Untrusted exchange-rate provider endpoint.",
                    )
                }

                connection = (parsedUrl.openConnection() as HttpsURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "Lucy-Android/1.0")
                }

                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    val unsupported = code == HttpURLConnection.HTTP_NOT_FOUND || code == 422
                    val msg = when {
                        code == 429 -> "Rate limit exceeded by exchange-rate provider."
                        unsupported -> "Currency or pair is not supported by this reference feed."
                        code >= 500 -> "Exchange-rate service is temporarily unavailable ($code)."
                        else -> "Exchange-rate provider returned HTTP $code."
                    }
                    return@withContext ExchangeRateNetworkResponse.HttpError(
                        statusCode = code,
                        message = msg,
                        unsupportedPair = unsupported,
                    )
                }

                val body = readUtf8Bounded(connection.inputStream, MAX_RESPONSE_BYTES)
                    ?: return@withContext ExchangeRateNetworkResponse.InvalidPayload(
                        "Exchange-rate response exceeded allowed payload size.",
                    )
                ExchangeRateNetworkResponse.Success(body)
            } catch (e: UnknownHostException) {
                ExchangeRateNetworkResponse.NetworkFailure(
                    message = "Unable to reach exchange-rate service. Check your internet connection.",
                    isTimeoutOrOffline = true,
                )
            } catch (e: SocketTimeoutException) {
                ExchangeRateNetworkResponse.NetworkFailure(
                    message = "Exchange-rate request timed out.",
                    isTimeoutOrOffline = true,
                )
            } catch (e: IOException) {
                ExchangeRateNetworkResponse.NetworkFailure(
                    message = e.message ?: "Network error while fetching exchange rates.",
                    isTimeoutOrOffline = true,
                )
            } catch (t: Throwable) {
                ExchangeRateNetworkResponse.NetworkFailure(
                    message = t.message ?: "Unexpected failure reading exchange rates.",
                    isTimeoutOrOffline = false,
                )
            } finally {
                connection?.disconnect()
            }
        }

    private fun readUtf8Bounded(stream: InputStream, maxBytes: Int): String? {
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    return null
                }
                out.write(buffer, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    private fun normalizeAndValidateIsoCode(raw: String): String? {
        val cleaned = raw.trim().uppercase(Locale.US)
        return cleaned.takeIf { ISO_CODE_REGEX.matches(it) }
    }

    companion object {
        private val ALLOWED_HOSTS = setOf("open.er-api.com", "api.frankfurter.dev")
        private val ISO_CODE_REGEX = Regex("""^[A-Z]{3}$""")
        private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 10_000
        private const val MAX_RESPONSE_BYTES = 512 * 1024
    }
}
