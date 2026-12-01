package com.example.data.weread

import com.example.data.local.CoverImageStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Official Tencent WeRead Agent API Gateway client (v1.0.6).
 * - Sends POST requests exclusively to the fixed HTTPS gateway endpoint.
 * - Keeps all request parameters flat at JSON top-level alongside `api_name` and `skill_version`.
 * - Enforces bounded response sizes and strict CDN host allowlisting for cover downloads.
 */
class WeReadGatewayClient {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val shelfAdapter = moshi.adapter(WeReadShelfResponse::class.java)
    private val notebooksAdapter = moshi.adapter(WeReadNotebooksResponse::class.java)
    private val bookmarksAdapter = moshi.adapter(WeReadBookmarkListResponse::class.java)
    private val mineReviewsAdapter = moshi.adapter(WeReadMineReviewsResponse::class.java)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(18, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(18, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    suspend fun fetchShelf(apiKey: String): WeReadShelfResponse = withContext(Dispatchers.IO) {
        val raw = postGateway(apiKey = apiKey, apiName = "/shelf/sync")
        val parsed = shelfAdapter.fromJson(raw) ?: error("微信读书书架数据解析失败")
        checkApiError(parsed.errcode, parsed.errmsg, "拉取书架")
        parsed
    }

    suspend fun fetchAllNotebooks(apiKey: String): List<WeReadNotebookItem> = withContext(Dispatchers.IO) {
        val allItems = mutableListOf<WeReadNotebookItem>()
        val seenBookIds = mutableSetOf<String>()
        var lastSort: Long? = null
        var page = 0

        while (page < MAX_PAGINATION_PAGES) {
            page++
            val params = mutableMapOf<String, Any>("count" to 100)
            if (lastSort != null) {
                params["lastSort"] = lastSort
            }
            val raw = postGateway(apiKey = apiKey, apiName = "/user/notebooks", params = params)
            val parsed = notebooksAdapter.fromJson(raw) ?: error("微信读书笔记目录解析失败")
            checkApiError(parsed.errcode, parsed.errmsg, "拉取笔记目录")

            var addedInPage = 0
            for (item in parsed.books) {
                if (item.bookId.isNotBlank() && seenBookIds.add(item.bookId)) {
                    allItems.add(item)
                    addedInPage++
                }
            }

            val nextCursor = parsed.books.lastOrNull()?.sort
            if (parsed.hasMore != 1 || nextCursor == null || nextCursor == lastSort || addedInPage == 0) {
                break
            }
            lastSort = nextCursor
        }
        allItems
    }

    suspend fun fetchBookmarks(apiKey: String, bookId: String): WeReadBookmarkListResponse =
        withContext(Dispatchers.IO) {
            val raw = postGateway(
                apiKey = apiKey,
                apiName = "/book/bookmarklist",
                params = mapOf("bookId" to bookId)
            )
            val parsed = bookmarksAdapter.fromJson(raw) ?: error("划线数据解析失败")
            checkApiError(parsed.errcode, parsed.errmsg, "拉取划线")
            parsed
        }

    suspend fun fetchAllMyReviews(apiKey: String, bookId: String): List<WeReadMineReviewBody> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<WeReadMineReviewBody>()
            val seenIds = mutableSetOf<String>()
            var syncKey = 0L
            var page = 0

            while (page < MAX_PAGINATION_PAGES) {
                page++
                // Note: per notes.md, /review/list/mine expects lowercase `bookid`
                val raw = postGateway(
                    apiKey = apiKey,
                    apiName = "/review/list/mine",
                    params = mapOf(
                        "bookid" to bookId,
                        "synckey" to syncKey,
                        "count" to 50
                    )
                )
                val parsed = mineReviewsAdapter.fromJson(raw) ?: error("想法数据解析失败")
                checkApiError(parsed.errcode, parsed.errmsg, "拉取个人想法")

                var addedInPage = 0
                for (wrapper in parsed.reviews) {
                    val body = wrapper.review ?: continue
                    val id = body.reviewId?.takeIf { it.isNotBlank() }
                        ?: wrapper.reviewId?.takeIf { it.isNotBlank() }
                        ?: "${body.createTime}_${body.content.hashCode()}"
                    if (seenIds.add(id)) {
                        results.add(body.copy(reviewId = id))
                        addedInPage++
                    }
                }

                if (parsed.hasMore != 1 || parsed.synckey == syncKey || addedInPage == 0) {
                    break
                }
                syncKey = parsed.synckey
            }
            results
        }

    /**
     * Downloads a book cover strictly from allowlisted Tencent/WeRead HTTPS CDN hosts.
     */
    suspend fun downloadCoverBytes(rawUrl: String?): ByteArray? = withContext(Dispatchers.IO) {
        val safeUrl = validateAllowedCoverUrl(rawUrl) ?: return@withContext null
        runCatching {
            val request = Request.Builder()
                .url(safeUrl)
                .get()
                .header("Accept", "image/*")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                readStreamBounded(body.byteStream(), CoverImageStore.MAX_COVER_FILE_BYTES)
            }
        }.getOrNull()
    }

    private fun postGateway(
        apiKey: String,
        apiName: String,
        params: Map<String, Any> = emptyMap()
    ): String {
        val cleanKey = sanitizeApiKey(apiKey)
        val payload = JSONObject().apply {
            put("api_name", apiName)
            put("skill_version", SKILL_VERSION)
            params.forEach { (k, v) -> put(k, v) }
        }
        val request = Request.Builder()
            .url(GATEWAY_URL)
            .header("Authorization", "Bearer $cleanKey")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val rawBytes = response.body?.byteStream()?.use { stream ->
                readStreamBounded(stream, MAX_JSON_RESPONSE_BYTES)
            } ?: ByteArray(0)
            val text = rawBytes.toString(Charsets.UTF_8)

            if (!response.isSuccessful) {
                val hint = when (response.code) {
                    401, 403 -> "API Key 无效或已过期，请前往微信读书重新获取"
                    429 -> "请求过于频繁，请稍后再试"
                    else -> "微信读书接口返回异常（HTTP ${response.code}）"
                }
                error(hint)
            }
            return text
        }
    }

    private fun checkApiError(errcode: Int, errmsg: String?, actionLabel: String) {
        if (errcode != 0) {
            val detail = errmsg?.trim().orEmpty()
            val message = when {
                errcode == -2012 || errcode == -2010 || detail.contains("key", ignoreCase = true) ||
                    detail.contains("auth", ignoreCase = true) || detail.contains("token", ignoreCase = true) ->
                    "微信读书 API Key 鉴权失败（$errcode），请检查或重新获取密钥"
                detail.isNotEmpty() -> "$actionLabel 失败：$detail（$errcode）"
                else -> "$actionLabel 失败（错误码 $errcode）"
            }
            error(message)
        }
    }

    private fun sanitizeApiKey(rawKey: String): String {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty() || cleaned.contains('\n') || cleaned.contains('\r')) {
            error("微信读书 API Key 格式无效，请重新检查")
        }
        return cleaned
    }

    private fun readStreamBounded(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                error("响应数据超出安全大小上限")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    companion object {
        const val GATEWAY_URL = "https://i.weread.qq.com/api/agent/gateway"
        const val SKILL_VERSION = "1.0.6"
        private const val MAX_JSON_RESPONSE_BYTES = 10L * 1024L * 1024L
        private const val MAX_PAGINATION_PAGES = 20
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val ALLOWED_COVER_HOST_SUFFIXES = listOf(
            "qq.com",
            "qpic.cn",
            "myqcloud.com"
        )

        /**
         * Validates that a cover URL targets only allowlisted Tencent/WeRead CDN domains over HTTPS.
         */
        fun validateAllowedCoverUrl(rawUrl: String?): String? {
            if (rawUrl.isNullOrBlank()) return null
            val trimmed = rawUrl.trim()
            val parsed = trimmed.toHttpUrlOrNull() ?: return null
            val host = parsed.host.lowercase(Locale.US)
            val isAllowedHost = ALLOWED_COVER_HOST_SUFFIXES.any { suffix ->
                host == suffix || host.endsWith(".$suffix")
            }
            if (!isAllowedHost) return null
            if (parsed.scheme != "https" && parsed.scheme != "http") return null
            return parsed.newBuilder().scheme("https").build().toString()
        }
    }
}
