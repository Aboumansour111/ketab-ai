package ir.ketab.ai

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data class Msg(
    val user: Boolean,
    val text: String,
    val sources: List<Source> = emptyList(),
    val error: Boolean = false,
    val cached: Boolean = false,
    val ts: Long = 0L,
    val book: String? = null,
)

/** متن سهمیه برای نمایش؛ null یعنی سهمیه‌ای تعریف نشده و چیزی نشان داده نمی‌شود */
fun quotaLabel(remaining: Int?): String? = when {
    remaining == null -> null
    remaining <= 0 -> "سهمیهٔ امروز تمام شده؛ جستجو همچنان رایگان است"
    else -> "سهمیهٔ امروز: ${remaining.fa()} پرسش باقی مانده"
}

class AppVM(app: Application) : AndroidViewModel(app) {
    val store = Store(app).also { Api.deviceId = it.deviceId }
    var books by mutableStateOf(store.cachedBooks()); private set
    var booksError by mutableStateOf<String?>(null); private set
    val messages = mutableStateListOf<Msg>()
    var thinking by mutableStateOf(false); private set
    var remaining by mutableStateOf<Int?>(null); private set
    var scope by mutableStateOf<String?>(null)
    val downloads = mutableStateMapOf<String, Float>()
    var offlineTick by mutableIntStateOf(0); private set

    var searchQuery by mutableStateOf("")
    var hits by mutableStateOf<List<Hit>>(emptyList()); private set
    var searching by mutableStateOf(false); private set
    var searchError by mutableStateOf<String?>(null); private set

    init {
        refreshBooks()
        viewModelScope.launch {
            val old = withContext(Dispatchers.IO) { store.loadChat() }
            if (messages.isEmpty()) messages.addAll(old)
        }
        refreshQuota()
    }

    fun refreshBooks() = viewModelScope.launch {
        runCatching { Api.books() }.onSuccess { store.syncVersions(it); books = it; store.saveBooks(it); booksError = null; offlineTick++ }
            .onFailure { if (books.isEmpty()) booksError = it.message }
    }
    fun title(id: String) = books.firstOrNull { it.id == id }?.title ?: id

    /** خواندن سهمیه بدون مصرف؛ اگر سرور قدیمی باشد یا اینترنت نباشد بی‌صدا رد می‌شود */
    fun refreshQuota() = viewModelScope.launch {
        runCatching { Api.quota() }.onSuccess { remaining = it.remaining }
    }

    private fun persist() {
        val snap = messages.toList()
        viewModelScope.launch(Dispatchers.IO) { store.saveChat(snap) }
    }

    fun ask(q: String) {
        val t = q.trim(); if (t.isEmpty() || thinking) return
        val book = scope
        messages += Msg(true, t, ts = System.currentTimeMillis(), book = book); thinking = true
        persist()
        viewModelScope.launch {
            runCatching { Api.ask(t, book) }
                .onSuccess { r ->
                    messages += Msg(false, r.answer, r.sources.distinctBy { it.book to it.page }, cached = r.cached, ts = System.currentTimeMillis(), book = book)
                    remaining = r.remaining
                }
                .onFailure { messages += Msg(false, it.message ?: "خطا", error = true, ts = System.currentTimeMillis(), book = book) }
            thinking = false
            persist()
        }
    }
    /** حذف یک پیام؛ اگر پرسش کاربر باشد، پاسخِ بلافاصله بعدش هم حذف می‌شود */
    fun deleteAt(i: Int) {
        if (i !in messages.indices || thinking) return
        val isUser = messages[i].user
        messages.removeAt(i)
        if (isUser && i < messages.size && !messages[i].user) messages.removeAt(i)
        persist()
    }
    /** ویرایش پرسش: پیام‌های از این پرسش به بعد حذف و پرسش تازه فرستاده می‌شود */
    fun editAt(i: Int, newText: String) {
        if (i !in messages.indices || thinking || newText.isBlank()) return
        while (messages.size > i) messages.removeAt(messages.size - 1)
        ask(newText)
    }
    fun clearChat() {
        messages.clear()
        viewModelScope.launch(Dispatchers.IO) { store.clearChat() }
    }

    fun search() {
        val q = searchQuery.trim(); if (q.isEmpty()) return
        searching = true; searchError = null
        viewModelScope.launch {
            runCatching { Api.search(q) }.onSuccess { hits = it; if (it.isEmpty()) searchError = "نتیجه‌ای پیدا نشد." }
                .onFailure { searchError = it.message }
            searching = false
        }
    }

    fun download(b: Book) {
        if (downloads.containsKey(b.id)) return
        downloads[b.id] = 0f
        viewModelScope.launch {
            runCatching { store.download(b) { p -> downloads[b.id] = p } }
            downloads.remove(b.id); offlineTick++
        }
    }
    fun removeOffline(b: Book) { store.deleteOffline(b.id); offlineTick++ }
}
