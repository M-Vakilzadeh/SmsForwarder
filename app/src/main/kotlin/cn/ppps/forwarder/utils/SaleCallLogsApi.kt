package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.setting.WebhookSetting
import cn.ppps.forwarder.utils.sender.WebhookResult
import cn.ppps.forwarder.utils.sender.WebhookSyncUtils
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/**
 * Client for the read-only n8n API that lists sale_call_logs for one user and Jalali date range.
 *
 * The server address is derived from the already configured webhook sender, and the request uses
 * the API key stored in [SettingUtils.saleCallLogsApiKey].
 */
object SaleCallLogsApi {

    const val API_KEY_HEADER = "X-API-KEY"
    const val ENDPOINT_PATH = "/webhook/v1/sale-call-logs"
    const val BATCH_ENDPOINT_PATH = "/webhook/v1/sale-call-logs/batch"
    const val DEFAULT_PAGE_SIZE = 500
    private const val MAX_PAGES = 1000

    data class Page(
        val rows: List<SaleCallLogRow>,
        val hasMore: Boolean,
        val nextCursor: String?,
    )

    data class BatchOutcome(
        val received: Int,
        val inserted: Int,
        val skippedExisting: Int,
    )

    sealed class FetchResult {
        data class Success(val rows: List<SaleCallLogRow>) : FetchResult()
        data class Failure(val reason: String, val retryable: Boolean) : FetchResult()
    }

    sealed class BatchResult {
        data class Success(val outcome: BatchOutcome) : BatchResult()
        data class Failure(val reason: String, val retryable: Boolean) : BatchResult()
    }

    //Gson can put null into non-null Kotlin fields for JSON nulls, so parse into nullable DTOs and sanitize
    private data class ApiRow(
        @SerializedName("id") val id: Int? = null,
        @SerializedName("number") val number: String? = null,
        @SerializedName("call_type") val callType: String? = null,
        @SerializedName("pdate") val pdate: Int? = null,
        @SerializedName("time") val time: String? = null,
        @SerializedName("duration") val duration: Int? = null,
    )

    private data class ApiPage(
        @SerializedName("ok") val ok: Boolean? = null,
        @SerializedName("error") val error: String? = null,
        @SerializedName("rows") val rows: List<ApiRow?>? = null,
        @SerializedName("has_more") val hasMore: Boolean? = null,
        @SerializedName("next_cursor") val nextCursor: String? = null,
    )

    private data class ApiBatchResponse(
        @SerializedName("ok") val ok: Boolean? = null,
        @SerializedName("error") val error: String? = null,
        @SerializedName("received") val received: Int? = null,
        @SerializedName("inserted") val inserted: Int? = null,
        @SerializedName("skipped_existing") val skippedExisting: Int? = null,
    )

    fun endpointUrl(webServer: String): String {
        val base = ServerInfo.baseUrl("", webServer.trim())
        if (base.isBlank()) return ""
        return base + ENDPOINT_PATH
    }

    fun batchEndpointUrl(webServer: String): String {
        val base = ServerInfo.baseUrl("", webServer.trim())
        if (base.isBlank()) return ""
        return base + BATCH_ENDPOINT_PATH
    }

    fun buildRequestBody(
        user: String,
        fromPdate: Int,
        toPdate: Int,
        cursor: String?,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): String {
        val body = LinkedHashMap<String, Any>()
        body["user"] = user
        body["from_pdate"] = fromPdate
        body["to_pdate"] = toPdate
        body["limit"] = limit
        if (!cursor.isNullOrBlank()) body["cursor"] = cursor
        return Gson().toJson(body)
    }

    fun parsePage(body: String): Page {
        val page = try {
            Gson().fromJson(body, ApiPage::class.java)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid server response", e)
        } ?: throw IllegalArgumentException("Invalid server response")
        if (page.ok != true) throw IllegalArgumentException(page.error ?: "Server returned an error")
        return Page(
            rows = page.rows.orEmpty().mapNotNull { row ->
                row?.let {
                    SaleCallLogRow(
                        id = it.id ?: 0,
                        number = it.number.orEmpty(),
                        callType = it.callType.orEmpty(),
                        pdate = it.pdate ?: 0,
                        time = it.time.orEmpty(),
                        duration = it.duration ?: 0,
                    )
                }
            },
            hasMore = page.hasMore == true,
            nextCursor = page.nextCursor?.takeIf { it.isNotBlank() },
        )
    }

    fun buildBatchRequestBody(user: String, rows: List<SaleCallBatchRow>, expertPhone: String = ""): String =
        Gson().toJson(SaleCallBatchRequest(user = user, expertPhone = expertPhone, calls = rows))

    fun parseBatchResponse(body: String): BatchOutcome {
        val response = try {
            Gson().fromJson(body, ApiBatchResponse::class.java)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid server response", e)
        } ?: throw IllegalArgumentException("Invalid server response")
        if (response.ok != true) throw IllegalArgumentException(response.error ?: "Server returned an error")
        return BatchOutcome(
            received = response.received ?: 0,
            inserted = response.inserted ?: 0,
            skippedExisting = response.skippedExisting ?: 0,
        )
    }

    fun postBatch(
        setting: WebhookSetting,
        apiKey: String,
        user: String,
        rows: List<SaleCallBatchRow>,
        expertPhone: String = "",
    ): BatchResult {
        val url = batchEndpointUrl(setting.webServer)
        if (url.isBlank()) return BatchResult.Failure("Server is not configured", false)
        if (user.isBlank()) return BatchResult.Failure("Device name is not configured", false)
        if (apiKey.isBlank()) return BatchResult.Failure("API key is not configured", false)
        if (rows.isEmpty()) return BatchResult.Failure("Empty batch", false)
        if (rows.size > SaleCallSync.BATCH_SIZE) {
            return BatchResult.Failure("Batch is larger than ${SaleCallSync.BATCH_SIZE}", false)
        }
        val body = buildBatchRequestBody(user, rows, expertPhone)
        val responseBody = when (val result = WebhookSyncUtils.postJson(
            setting, url, body, mapOf(API_KEY_HEADER to apiKey)
        )) {
            is WebhookResult.Success -> result.body
            is WebhookResult.PermanentFailure -> return BatchResult.Failure(result.reason, false)
            is WebhookResult.RetryableFailure -> return BatchResult.Failure(result.reason, true)
        }
        return try {
            BatchResult.Success(parseBatchResponse(responseBody))
        } catch (e: Exception) {
            BatchResult.Failure(e.message ?: "Invalid server response", false)
        }
    }

    fun fetchRange(
        setting: WebhookSetting,
        apiKey: String,
        user: String,
        fromPdate: Int,
        toPdate: Int,
        maxPages: Int = MAX_PAGES,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): FetchResult {
        val url = endpointUrl(setting.webServer)
        if (url.isBlank()) return FetchResult.Failure("Server is not configured", false)
        if (user.isBlank()) return FetchResult.Failure("Device name is not configured", false)
        if (apiKey.isBlank()) return FetchResult.Failure("API key is not configured", false)

        val rows = ArrayList<SaleCallLogRow>()
        var cursor: String? = null
        val seenCursors = HashSet<String>()
        var pages = 0
        while (true) {
            if (pages >= maxPages) return FetchResult.Failure("Too many server pages", false)
            val requestBody = buildRequestBody(user, fromPdate, toPdate, cursor, pageSize)
            val responseBody = when (val result = WebhookSyncUtils.postJson(
                setting, url, requestBody, mapOf(API_KEY_HEADER to apiKey)
            )) {
                is WebhookResult.Success -> result.body
                is WebhookResult.PermanentFailure -> return FetchResult.Failure(result.reason, false)
                is WebhookResult.RetryableFailure -> return FetchResult.Failure(result.reason, true)
            }
            val page = try {
                parsePage(responseBody)
            } catch (e: Exception) {
                return FetchResult.Failure(e.message ?: "Invalid server response", false)
            }
            rows.addAll(page.rows)
            pages++
            if (!page.hasMore) break
            val next = page.nextCursor
            if (next == null) return FetchResult.Failure("Missing next cursor", false)
            if (!seenCursors.add(next)) return FetchResult.Failure("Repeated server cursor", false)
            cursor = next
        }
        return FetchResult.Success(rows)
    }
}
