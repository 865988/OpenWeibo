package com.openweibo.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class WeiboEmoji(
    val phrase: String,
    val url: String
)

/**
 * Shared registry mapping Weibo emoji tokens (e.g. "[doge]", "[允悲]") to their
 * official face.t.sinajs.cn PNG URLs. Automatically learns new tokens from
 * parsed HTML <img> tags and loads the full official catalog on demand.
 */
object WeiboEmojiRegistry {
    private const val CDN = "https://face.t.sinajs.cn/t4/appstyle/expression/ext/normal"

    private val builtIn: List<WeiboEmoji> = listOf(
        WeiboEmoji("[doge]", "$CDN/a1/2018new_doge02_org.png"),
        WeiboEmoji("[喵喵]", "$CDN/7b/2018new_miaomiao_org.png"),
        WeiboEmoji("[允悲]", "$CDN/83/2018new_kuxiao_org.png"),
        WeiboEmoji("[笑cry]", "$CDN/4a/2018new_xiaoku_thumb.png"),
        WeiboEmoji("[吃瓜]", "$CDN/01/2018new_chigua_org.png"),
        WeiboEmoji("[二哈]", "$CDN/22/2018new_erha_org.png"),
        WeiboEmoji("[微笑]", "$CDN/e3/2018new_weixioa02_org.png"),
        WeiboEmoji("[嘻嘻]", "$CDN/33/2018new_xixi_org.png"),
        WeiboEmoji("[哈哈]", "$CDN/8f/2018new_haha_org.png"),
        WeiboEmoji("[爱你]", "$CDN/f6/2018new_aini_org.png"),
        WeiboEmoji("[挖鼻]", "$CDN/9a/2018new_wabi_thumb.png"),
        WeiboEmoji("[吃惊]", "$CDN/49/2018new_chijing_org.png"),
        WeiboEmoji("[晕]", "$CDN/07/2018new_yun_org.png"),
        WeiboEmoji("[泪]", "$CDN/6e/2018new_leimu_org.png"),
        WeiboEmoji("[馋嘴]", "$CDN/fa/2018new_chanzui_org.png"),
        WeiboEmoji("[抓狂]", "$CDN/17/2018new_zhuakuang_org.png"),
        WeiboEmoji("[哼]", "$CDN/7c/2018new_heng_org.png"),
        WeiboEmoji("[可爱]", "$CDN/09/2018new_keai_org.png"),
        WeiboEmoji("[怒]", "$CDN/f6/2018new_nu_org.png"),
        WeiboEmoji("[汗]", "$CDN/28/2018new_han_org.png"),
        WeiboEmoji("[害羞]", "$CDN/c1/2018new_haixiu_org.png"),
        WeiboEmoji("[睡觉]", "$CDN/e2/2018new_shuijiao_thumb.png"),
        WeiboEmoji("[钱]", "$CDN/a2/2018new_qian_org.png"),
        WeiboEmoji("[偷笑]", "$CDN/71/2018new_touxiao_org.png"),
        WeiboEmoji("[酷]", "$CDN/c4/2018new_ku_org.png"),
        WeiboEmoji("[衰]", "$CDN/a2/2018new_shuai_org.png"),
        WeiboEmoji("[闭嘴]", "$CDN/62/2018new_bizui_org.png"),
        WeiboEmoji("[鄙视]", "$CDN/da/2018new_bishi_org.png"),
        WeiboEmoji("[花心]", "$CDN/9d/2018new_huaxin_org.png"),
        WeiboEmoji("[鼓掌]", "$CDN/6e/2018new_guzhang_org.png"),
        WeiboEmoji("[悲伤]", "$CDN/ee/2018new_beishang_org.png"),
        WeiboEmoji("[思考]", "$CDN/30/2018new_sikao_org.png"),
        WeiboEmoji("[生病]", "$CDN/3b/2018new_shengbing_org.png"),
        WeiboEmoji("[亲亲]", "$CDN/2c/2018new_qinqin_org.png"),
        WeiboEmoji("[怒骂]", "$CDN/87/2018new_zhouma_org.png"),
        WeiboEmoji("[太开心]", "$CDN/1e/2018new_taikaixin_org.png"),
        WeiboEmoji("[懒得理你]", "$CDN/d6/2018new_landelini_org.png"),
        WeiboEmoji("[嘘]", "$CDN/b0/2018new_xu_org.png"),
        WeiboEmoji("[委屈]", "$CDN/a5/2018new_weiqu_org.png"),
        WeiboEmoji("[吐]", "$CDN/08/2018new_tu_org.png"),
        WeiboEmoji("[可怜]", "$CDN/96/2018new_kelian_org.png"),
        WeiboEmoji("[打哈欠]", "$CDN/55/2018new_dahaqian_org.png"),
        WeiboEmoji("[挤眼]", "$CDN/43/2018new_jiyan_org.png"),
        WeiboEmoji("[失望]", "$CDN/aa/2018new_shiwang_org.png"),
        WeiboEmoji("[疑问]", "$CDN/b8/2018new_ningwen_org.png"),
        WeiboEmoji("[拜拜]", "$CDN/fd/2018new_baibai_org.png"),
        WeiboEmoji("[黑线]", "$CDN/a3/2018new_heixian_org.png"),
        WeiboEmoji("[阴险]", "$CDN/ab/2018new_yinxian_org.png"),
        WeiboEmoji("[打脸]", "$CDN/cb/2018new_dalian_org.png"),
        WeiboEmoji("[傻眼]", "$CDN/dd/2018new_shayan_org.png"),
        WeiboEmoji("[心]", "$CDN/8a/2018new_xin_org.png"),
        WeiboEmoji("[伤心]", "$CDN/6c/2018new_xinsui_org.png"),
        WeiboEmoji("[鲜花]", "$CDN/d4/2018new_xianhua_org.png"),
        WeiboEmoji("[赞]", "$CDN/e6/2018new_zan_org.png"),
        WeiboEmoji("[弱]", "$CDN/3d/2018new_ruo_org.png"),
        WeiboEmoji("[握手]", "$CDN/e9/2018new_woshou_org.png"),
        WeiboEmoji("[耶]", "$CDN/29/2018new_ye_org.png"),
        WeiboEmoji("[good]", "$CDN/8a/2018new_good_org.png"),
        WeiboEmoji("[ok]", "$CDN/45/2018new_ok_org.png"),
        WeiboEmoji("[加油]", "$CDN/9f/2018new_jiayou_org.png"),
        WeiboEmoji("[跪了]", "$CDN/75/2018new_gui_org.png"),
        WeiboEmoji("[抱抱]", "$CDN/42/2018new_baobao_org.png"),
        WeiboEmoji("[摊手]", "$CDN/62/2018new_tanshou_org.png"),
        WeiboEmoji("[费解]", "$CDN/2a/2018new_wenhao_org.png")
    )

    private val map = ConcurrentHashMap<String, String>().apply {
        builtIn.forEach { put(it.phrase, it.url) }
    }

    private val _catalog = MutableStateFlow(builtIn)
    val catalog: StateFlow<List<WeiboEmoji>> = _catalog.asStateFlow()

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private val remoteLoaded = AtomicBoolean(false)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun urlFor(phrase: String): String? = map[phrase]

    fun register(phrase: String, rawUrl: String) {
        val key = phrase.trim()
        if (!key.startsWith("[") || !key.endsWith("]") || key.length !in 3..16) return
        val normalized = normalizeUrl(rawUrl) ?: return
        val previous = map.putIfAbsent(key, normalized)
        if (previous == null) {
            _version.value += 1
        }
    }

    suspend fun ensureRemoteCatalogLoaded() {
        if (!remoteLoaded.compareAndSet(false, true)) return
        withContext(Dispatchers.IO) {
            val fetched = runCatching { fetchMobileEmojiConfig() }.getOrNull()
            if (fetched.isNullOrEmpty()) return@withContext
            val merged = LinkedHashMap<String, WeiboEmoji>()
            builtIn.forEach { merged[it.phrase] = it }
            fetched.forEach { emoji ->
                map[emoji.phrase] = emoji.url
                merged.putIfAbsent(emoji.phrase, emoji)
            }
            _catalog.value = merged.values.toList()
            _version.value += 1
        }
    }

    private fun fetchMobileEmojiConfig(): List<WeiboEmoji> {
        val request = Request.Builder()
            .url("https://m.weibo.cn/api/config/emojiconfig")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 16; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36")
            .header("Accept", "application/json, text/plain, */*")
            .header("Referer", "https://m.weibo.cn/")
            .build()
        val body = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            response.body?.string().orEmpty()
        }
        if (body.isBlank()) return emptyList()
        val root = json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val data = root["data"] as? JsonObject ?: return emptyList()
        val result = ArrayList<WeiboEmoji>()
        fun collectFromArray(arr: JsonArray?) {
            arr?.forEach { element ->
                val obj = element as? JsonObject ?: return@forEach
                val phrase = obj["phrase"]?.jsonPrimitive?.content?.trim().orEmpty()
                val rawUrl = obj["url"]?.jsonPrimitive?.content?.trim().orEmpty()
                val url = normalizeUrl(rawUrl)
                if (phrase.startsWith("[") && phrase.endsWith("]") && url != null) {
                    result += WeiboEmoji(phrase = phrase, url = url)
                }
            }
        }
        (data["usual"] as? JsonObject)?.values?.forEach { collectFromArray(it as? JsonArray) }
        (data["more"] as? JsonObject)?.values?.forEach { collectFromArray(it as? JsonArray) }
        return result.distinctBy { it.phrase }
    }

    private fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val https = when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://") -> "https://${trimmed.removePrefix("http://")}"
            trimmed.startsWith("https://") -> trimmed
            else -> return null
        }
        return https.takeIf {
            it.contains("sinaimg.cn") || it.contains("sinajs.cn") || it.contains("weibo.cn")
        }
    }
}
