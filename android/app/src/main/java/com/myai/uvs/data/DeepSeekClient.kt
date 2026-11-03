package com.myai.uvs.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class ApiException(message: String, val detail: String? = null) : Exception(message)

/**
 * 直连 DeepSeek。只在这里读 Key，任何日志都不打印 Key。
 * 与 Web 版 `app/api/parse/route.ts` 的 callModel 对齐：temperature 0.3、json_object、60 秒超时。
 */
class DeepSeekClient(private val apiKeyProvider: () -> String?) {

    companion object {
        const val ENDPOINT = "https://api.deepseek.com/chat/completions"
        const val MODELS_ENDPOINT = "https://api.deepseek.com/models"
        const val DEFAULT_MODEL = "deepseek-chat"
        val MODELS = listOf("deepseek-chat", "deepseek-reasoner")

        private const val TRANSLATE_SYSTEM = """你是视频提示词的译者。把中文视频创作提示词译成自然、地道的英文，供视频生成模型直接使用。

要求：
1. 不要逐字直译。按英语视频提示词的惯用表达重写，读起来像人写的。
2. 使用行业通用术语：close-up / medium shot / dolly-in / handheld / dolly / zoom / warm lighting / soft light 等。
3. 时长、画幅（如 5 seconds, 9:16 vertical）照原样保留。
4. 所有硬性要求（不要出现真人、不要品牌标识等）必须完整译出，放在结尾。
5. 不要添加原文没有的内容，不要解释，不要 markdown，只输出译文一段话。"""
    }

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(70, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private fun key(): String {
        val k = apiKeyProvider()?.trim().orEmpty()
        if (k.isEmpty()) throw ApiException("还没填 DeepSeek API Key，去「设置」里粘贴一下")
        return k
    }

    private fun post(url: String, body: JsonObject): JsonObject {
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${key()}")
            .addHeader("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()

        val response = try {
            http.newCall(request).execute()
        } catch (e: UnknownHostException) {
            throw ApiException("连不上 api.deepseek.com，检查一下网络", e.message)
        } catch (e: SocketTimeoutException) {
            throw ApiException("请求超时了，网络慢的话可以再点一次", e.message)
        } catch (e: ConnectException) {
            throw ApiException("连接被拒绝，检查网络或代理设置", e.message)
        } catch (e: IOException) {
            throw ApiException("网络出错：${e.message ?: "未知错误"}", e.message)
        }

        response.use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw httpError(res.code, text)
            return try {
                AppJson.parseToJsonElement(text).jsonObject
            } catch (e: Exception) {
                throw ApiException("模型接口返回的内容看不懂", text.take(300))
            }
        }
    }

    private fun httpError(code: Int, body: String): ApiException {
        val detail = runCatching {
            AppJson.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }.getOrNull()?.take(200) ?: body.take(200)
        val message = when (code) {
            401 -> "API Key 无效或已过期，去「设置」里重新粘贴一次"
            402 -> "账户余额不足，去 DeepSeek 控制台充值后再试"
            403 -> "这个 Key 没有调用权限"
            429 -> "请求太频繁了，等十几秒再试"
            in 500..599 -> "模型服务暂时不可用（$code），稍后再试"
            else -> "模型接口返回 $code"
        }
        return ApiException(message, detail)
    }

    /** 解析用：强制 JSON 输出 */
    fun chatJson(system: String, user: String, model: String, temperature: Double = 0.3): String {
        val body = buildJsonObject {
            put("model", model)
            put("temperature", temperature)
            put("response_format", buildJsonObject { put("type", "json_object") })
            put("messages", messages(system, user))
        }
        val payload = post(ENDPOINT, body)
        return contentOf(payload)
    }

    /** 翻译用：普通文本输出 */
    fun translate(text: String, model: String): String {
        val body = buildJsonObject {
            put("model", model)
            put("temperature", 0.4)
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "system"); put("content", TRANSLATE_SYSTEM) })
                add(buildJsonObject { put("role", "user"); put("content", text) })
            })
        }
        val payload = post(ENDPOINT, body)
        val out = contentOf(payload).trim()
        if (out.isEmpty()) throw ApiException("翻译结果为空，重试一次")
        return out
    }

    /** 设置页验证 Key：只请求模型列表，不消耗 token */
    fun verifyKey() {
        val request = Request.Builder()
            .url(MODELS_ENDPOINT)
            .addHeader("Authorization", "Bearer ${key()}")
            .get()
            .build()
        try {
            http.newCall(request).execute().use { res ->
                if (!res.isSuccessful) throw httpError(res.code, res.body?.string().orEmpty())
            }
        } catch (e: UnknownHostException) {
            throw ApiException("连不上 api.deepseek.com，检查一下网络")
        } catch (e: SocketTimeoutException) {
            throw ApiException("请求超时了，稍后再试")
        } catch (e: IOException) {
            throw ApiException("网络出错：${e.message ?: "未知错误"}")
        }
    }

    private fun messages(system: String, user: String): JsonArray = buildJsonArray {
        add(buildJsonObject { put("role", "system"); put("content", system) })
        add(buildJsonObject { put("role", "user"); put("content", user) })
    }

    private fun contentOf(payload: JsonObject): String {
        val choices = payload["choices"] as? JsonArray
        val content = choices?.firstOrNull()
            ?.jsonObject?.get("message")
            ?.jsonObject?.get("content")
            ?.jsonPrimitive?.content
        if (content.isNullOrEmpty()) throw ApiException("模型返回了空内容，重试一次")
        return content
    }
}
