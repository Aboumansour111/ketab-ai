package ir.ketab.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

@Serializable data class Book(val id: String, val title: String, val author: String = "", val pages: Int, val version: Long = 0)
@Serializable data class Page(val page: Int, val text: String, val chapter: String = "")
@Serializable data class Source(val book: String, val title: String, val page: Int)
@Serializable data class Hit(val book: String, val title: String, val page: Int, val score: Double = 0.0, val text: String)
/** یک نوبت قبلی گفتگو؛ سرور با آن پرسش‌های پیگیری («دلیلش چیه؟») را به پرسش مستقل تبدیل می‌کند */
@Serializable data class Turn(val q: String, val a: String = "")
@Serializable data class AskReq(val question: String, val book: String? = null, val history: List<Turn> = emptyList())
@Serializable data class AskRes(val answer: String, val sources: List<Source> = emptyList(), val remaining: Int? = null, val cached: Boolean = false, val question: String? = null)
@Serializable data class Err(val detail: String = "")
@Serializable data class QuotaRes(val limit: Int? = null, val remaining: Int? = null)
@Serializable data class Health(val ok: Boolean = false, val books: Int = 0, val chunks: Int = 0, val model: String = "")

/** یک پرسش و پاسخ در تاریخچهٔ ماندگار؛ [fav] یعنی نشان‌شده */
@Serializable
data class QaEntry(
    val id: Long,
    val question: String,
    val answer: String,
    val sources: List<Source> = emptyList(),
    val ts: Long = 0L,
    val book: String? = null,
    val fav: Boolean = false,
)

/** متن قابل اشتراک یک پاسخ همراه با منابع (کتاب و صفحه) */
fun shareText(question: String?, answer: String, sources: List<Source>): String = buildString {
    if (!question.isNullOrBlank()) append("❓ ").append(question.trim()).append("\n\n")
    append(plain(answer).trim())
    if (sources.isNotEmpty()) {
        append("\n\n📚 منابع:")
        sources.forEach { append("\n• ").append(it.title).append("، ص ").append(it.page.fa()) }
    }
    append("\n\n— کتاب‌یار")
}

/**
 * حداکثر [max] نوبت آخر گفتگوی جاری (پرسش + پاسخ موفق) با همان دامنهٔ کتاب و نه قدیمی‌تر از [maxAgeMs]؛
 * پیام‌های خطا کنار گذاشته می‌شوند. پاسخ‌ها کوتاه می‌شوند تا درخواست سبک بماند.
 */
fun recentTurns(msgs: List<Msg>, book: String?, now: Long, max: Int = 3, maxAgeMs: Long = 2 * 60 * 60 * 1000L): List<Turn> {
    val out = ArrayList<Turn>()
    var i = msgs.size - 1
    while (i >= 1 && out.size < max) {
        val a = msgs[i]; val q = msgs[i - 1]
        if (!a.user && !a.error && q.user) {
            if (a.book != book || now - a.ts > maxAgeMs) break
            out += Turn(q.text.take(300), plain(a.text).take(500)); i -= 2
        } else i -= 1
    }
    return out.reversed()
}

/** [offline] یعنی اصلاً به سرور نرسیدیم (اینترنت یا سرور در دسترس نیست) */
class ApiException(msg: String, val offline: Boolean = false, val code: Int = 0) : Exception(msg)

object Api {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).build()
    private val base = BuildConfig.API_BASE
    var deviceId = "anon"

    private suspend fun call(req: Request): String = withContext(Dispatchers.IO) {
        try {
            http.newCall(req).execute().use { r ->
                val body = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    val d = runCatching { json.decodeFromString<Err>(body).detail }.getOrNull()
                    throw ApiException(d?.takeIf { it.isNotBlank() } ?: "خطای سرور (${r.code.fa()})", code = r.code)
                }
                body
            }
        } catch (e: ApiException) { throw e
        } catch (e: java.net.SocketTimeoutException) { throw ApiException("پاسخ سرور بیش از حد طول کشید. دوباره تلاش کنید.", offline = true)
        } catch (e: Exception) { throw ApiException("اتصال به سرور برقرار نشد. اینترنت را بررسی کنید.", offline = true) }
    }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun books(): List<Book> = json.decodeFromString(call(Request.Builder().url("$base/books").build()))
    suspend fun pages(id: String, start: Int, count: Int = 50): List<Page> =
        json.decodeFromString(call(Request.Builder().url("$base/books/$id/pages?start=$start&count=$count").build()))
    suspend fun search(q: String, book: String? = null): List<Hit> =
        json.decodeFromString(call(Request.Builder().url("$base/search?q=${enc(q)}&k=25" + (book?.let { "&book=$it" } ?: "")).build()))
    suspend fun ask(q: String, book: String?, history: List<Turn> = emptyList()): AskRes {
        val body = json.encodeToString(AskReq(q, book, history)).toRequestBody("application/json".toMediaType())
        return json.decodeFromString(call(Request.Builder().url("$base/ask").header("X-Device-Id", deviceId).post(body).build()))
    }
    /** سهمیه باقی‌مانده امروز، بدون مصرف آن */
    suspend fun health(): Health = json.decodeFromString(call(Request.Builder().url("$base/health").build()))
    suspend fun quota(): QuotaRes =
        json.decodeFromString(call(Request.Builder().url("$base/quota").header("X-Device-Id", deviceId).build()))
}

/** ذخیره و بازخوانی تاریخچه گفتگو؛ فقط آخرین [MAX] پیام نگه داشته می‌شود */
object ChatCodec {
    const val MAX = 200
    private val json = Json { ignoreUnknownKeys = true }
    private val ser = ListSerializer(Msg.serializer())
    fun encode(list: List<Msg>): String = json.encodeToString(ser, list.takeLast(MAX))
    fun decode(s: String?): List<Msg> = if (s.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(ser, s) }.getOrDefault(emptyList())
}

/** تاریخچهٔ ماندگار پرسش و پاسخ؛ نشان‌شده‌ها هرگز به‌خاطر سقف حذف نمی‌شوند */
object QaCodec {
    const val MAX = 500
    private val json = Json { ignoreUnknownKeys = true }
    private val ser = ListSerializer(QaEntry.serializer())
    fun trim(list: List<QaEntry>): List<QaEntry> {
        if (list.size <= MAX) return list
        val extra = list.size - MAX; var dropped = 0
        return list.filter { e -> if (!e.fav && dropped < extra) { dropped++; false } else true }
    }
    fun encode(list: List<QaEntry>): String = json.encodeToString(ser, trim(list))
    fun decode(s: String?): List<QaEntry> = if (s.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(ser, s) }.getOrDefault(emptyList())
}

/** کتابخانه آفلاین + تنظیمات ساده */
class Store(private val ctx: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = ctx.getSharedPreferences("ketab", Context.MODE_PRIVATE)
    private val dir = File(ctx.filesDir, "books").apply { mkdirs() }
    private val mem = HashMap<String, MutableMap<Int, Page>>()

    val deviceId: String get() = prefs.getString("device", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("device", it).apply() }
    var fontSize: Float get() = prefs.getFloat("font", 18f); set(v) = prefs.edit().putFloat("font", v).apply()
    var sepia: Boolean get() = prefs.getBoolean("sepia", false); set(v) = prefs.edit().putBoolean("sepia", v).apply()
    /** ۰ = پیروی از سیستم، ۱ = روشن، ۲ = تیره */
    var themeMode: Int get() = prefs.getInt("theme", 0); set(v) = prefs.edit().putInt("theme", v).apply()
    /** اندازهٔ متن پاسخ‌ها (sp) */
    var answerFont: Float get() = prefs.getFloat("answer_font", 16f); set(v) = prefs.edit().putFloat("answer_font", v).apply()
    var onboarded: Boolean get() = prefs.getBoolean("onboarded", false); set(v) = prefs.edit().putBoolean("onboarded", v).apply()
    fun lastPage(book: String) = prefs.getInt("last_$book", 1)
    fun setLastPage(book: String, p: Int) = prefs.edit().putInt("last_$book", p).apply()
    fun bookmarks(book: String): Set<Int> = prefs.getStringSet("bm_$book", emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet()
    fun toggleBookmark(book: String, p: Int) {
        val s = bookmarks(book).toMutableSet(); if (!s.add(p)) s.remove(p)
        prefs.edit().putStringSet("bm_$book", s.map { it.toString() }.toSet()).apply()
    }

    private val chatFile = File(ctx.filesDir, "chat.json")
    fun saveChat(list: List<Msg>) = runCatching { chatFile.writeText(ChatCodec.encode(list)) }
    fun loadChat(): List<Msg> = ChatCodec.decode(runCatching { chatFile.readText() }.getOrNull())
    fun clearChat() { chatFile.delete() }

    private val qaFile = File(ctx.filesDir, "history.json")
    fun saveHistory(list: List<QaEntry>) = runCatching { qaFile.writeText(QaCodec.encode(list)) }
    fun loadHistory(): List<QaEntry> = QaCodec.decode(runCatching { qaFile.readText() }.getOrNull())

    fun cachedBooks(): List<Book> = runCatching { json.decodeFromString<List<Book>>(File(dir, "_books.json").readText()) }.getOrDefault(emptyList())
    fun saveBooks(b: List<Book>) = File(dir, "_books.json").writeText(json.encodeToString(b))
    fun isOffline(id: String) = File(dir, "$id.json").exists()
    fun deleteOffline(id: String) { File(dir, "$id.json").delete(); mem.remove(id) }

    private fun loadOffline(id: String): MutableMap<Int, Page>? = File(dir, "$id.json").takeIf { it.exists() }?.let { f ->
        json.decodeFromString(ListSerializer(Page.serializer()), f.readText()).associateBy { it.page }.toMutableMap().also { mem[id] = it }
    }

    /** اگر نسخه کتاب روی سرور عوض شده، نسخه آفلاین و کش قدیمی را پاک کن */
    fun syncVersions(books: List<Book>) = books.forEach { b ->
        val old = prefs.getLong("ver_${b.id}", -1)
        if (old != b.version) { if (old != -1L) deleteOffline(b.id); mem.remove(b.id); prefs.edit().putLong("ver_${b.id}", b.version).apply() }
    }

    suspend fun page(id: String, p: Int): Page = withContext(Dispatchers.IO) {
        (mem[id]?.get(p)) ?: loadOffline(id)?.get(p) ?: run {
            val m = mem.getOrPut(id) { HashMap() }
            val start = ((p - 1) / 25) * 25 + 1
            Api.pages(id, start, 25).forEach { m[it.page] = it }
            m[p] ?: Page(p, "")
        }
    }

    suspend fun download(book: Book, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val all = ArrayList<Page>(); var s = 1
        while (s <= book.pages) { all += Api.pages(book.id, s, 50); s += 50; progress(minOf(1f, (s - 1f) / book.pages)) }
        File(dir, "${book.id}.json").writeText(json.encodeToString(ListSerializer(Page.serializer()), all))
        mem.remove(book.id)
    }
}
