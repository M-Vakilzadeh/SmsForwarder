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
    const val DEFAULT_PAGE_SIZE = 500
    private const val MAX_PAGES = 40

    data class Page(
        val rows: List<SaleCallLogRow>,
        val hasMore: Boolean,
        val nextCursor: String?,
    )

    sealed class FetchResult {
        data class Success(val rows: List<SaleCallLogRow>) : FetchResult()
        data class Failure(val reason: String, val retryable: Boolean) : FetchResult()
    }

    private data class ApiPage(
        @SerializedName("ok") val ok: Boolean = false,
        @SerializedName("error") val error: String? = null,
        @SerializedName("rows") val rows: List<SaleCallLogRow>? = null,
        @SerializedName("has_more") val hasMore: Boolean = false,
        @SerializedName("next_cursor") val nextCursor: String? = null,
    )

    fun endpointUrl(webServer: String): String {
        val base = ServerInfo.baseUrl("", webServer.trim())
        if (base.isBlank()) return ""
        return base + ENDPOINT_PATH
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
        if (!page.ok) throw IllegalArgumentException(page.error ?: "Server returned an error")
        return Page(
            rows = page.rows ?: emptyList(),
            hasMore = page.hasMore,
            nextCursor = page.nextCursor?.takeIf { it.isNotBlank() },
        )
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
            cursor = next
        }
        return FetchResult.Success(rows)
    }
}
