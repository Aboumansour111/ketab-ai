package ir.ketab.ai

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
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
    /** شناسهٔ پاسخ در تاریخچه (برای نشان کردن)؛ ۰ یعنی ندارد */
    val id: Long = 0L,
    /** برای پیام خطا: پرسشی که باید دوباره فرستاده شود */
    val retry: String? = null,
    val offline: Boolean = false,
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
    var booksLoading by mutableStateOf(false); private set
    val messages = mutableStateListOf<Msg>()
    var thinking by mutableStateOf(false); private set
    var remaining by mutableStateOf<Int?>(null); private set
    var scope by mutableStateOf<String?>(null)
    val downloads = mutableStateMapOf<String, Float>()
    var offlineTick by mutableIntStateOf(0); private set

    var searchQuery by mutableStateOf("")
    var searchBook by mutableStateOf<String?>(null)
    var hits by mutableStateOf<List<Hit>>(emptyList()); private set
    var searching by mutableStateOf(false); private set
    var searchError by mutableStateOf<String?>(null); private set

    /* تنظیمات */
    var themeMode by mutableIntStateOf(store.themeMode); private set
    var answerFont by mutableFloatStateOf(store.answerFont); private set
    var readerFont by mutableFloatStateOf(store.fontSize); private set
    var onboarded by mutableStateOf(store.onboarded); private set

    /* تاریخچه و نشان‌شده‌ها */
    val history = mutableStateListOf<QaEntry>()
    var health by mutableStateOf<Health?>(null); private set
    var online by mutableStateOf(true); private set

    init {
        refreshBooks()
        viewModelScope.launch {
            val (old, h) = withContext(Dispatchers.IO) { store.loadChat() to store.loadHistory() }
            if (messages.isEmpty()) messages.addAll(old)
            if (history.isEmpty()) history.addAll(h)
        }
        refreshQuota()
        watchNetwork(app)
    }

    private var netCallback: ConnectivityManager.NetworkCallback? = null
    private fun watchNetwork(app: Application) = runCatching {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        online = cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { viewModelScope.launch { val was = online; online = true; if (!was) onReconnect() } }
            override fun onLost(network: Network) { viewModelScope.launch { online = false } }
        }
        cm.registerDefaultNetworkCallback(cb); netCallback = cb
    }

    override fun onCleared() {
        netCallback?.let { cb -> runCatching { (getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(cb) } }
        super.onCleared()
    }

    private fun onReconnect() {
        if (books.isEmpty() || booksError != null) refreshBooks()
        refreshQuota()
    }

    fun refreshBooks() = viewModelScope.launch {
        booksLoading = true
        runCatching { Api.books() }.onSuccess { store.syncVersions(it); books = it; store.saveBooks(it); booksError = null; offlineTick++ }
            .onFailure { booksError = if (books.isEmpty()) it.message else null }
        booksLoading = false
    }
    fun title(id: String) = books.firstOrNull { it.id == id }?.title ?: id

    /** خواندن سهمیه بدون مصرف؛ اگر سرور قدیمی باشد یا اینترنت نباشد بی‌صدا رد می‌شود */
    fun refreshQuota() = viewModelScope.launch {
        runCatching { Api.quota() }.onSuccess { remaining = it.remaining }
    }

    fun refreshHealth() = viewModelScope.launch {
        health = runCatching { Api.health() }.getOrNull()
    }

    private fun persist() {
        val snap = messages.toList()
        viewModelScope.launch(Dispatchers.IO) { store.saveChat(snap) }
    }
    private fun persistHistory() {
        val snap = history.toList()
        viewModelScope.launch(Dispatchers.IO) { store.saveHistory(snap) }
    }

    fun ask(q: String) {
        val t = q.trim(); if (t.isEmpty() || thinking) return
        val book = scope
        val turns = recentTurns(messages, book, System.currentTimeMillis())
        messages += Msg(true, t, ts = System.currentTimeMillis(), book = book); thinking = true
        persist()
        viewModelScope.launch {
            runCatching { Api.ask(t, book, turns) }
                .onSuccess { r ->
                    val now = System.currentTimeMillis()
                    val src = r.sources.distinctBy { it.book to it.page }
                    messages += Msg(false, r.answer, src, cached = r.cached, ts = now, book = book, id = now)
                    history += QaEntry(now, t, r.answer, src, now, book)
                    persistHistory()
                    if (r.remaining != null || remaining != null) remaining = r.remaining
                }
                .onFailure { e ->
                    val off = (e as? ApiException)?.offline == true
                    messages += Msg(false, e.message ?: "خطا", error = true, ts = System.currentTimeMillis(), book = book, retry = t, offline = off)
                }
            thinking = false
            persist()
        }
    }

    /** پیام خطا و پرسش پیش از آن را برمی‌دارد و پرسش را دوباره می‌فرستد */
    fun retry(m: Msg) {
        val q = m.retry ?: return
        if (thinking) return
        val i = messages.indexOf(m)
        if (i >= 0) { messages.removeAt(i); if (i - 1 >= 0 && messages[i - 1].user && messages[i - 1].text == q) messages.removeAt(i - 1) }
        scope = m.book
        ask(q)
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

    /** پرسش متناظر با یک پاسخ در گفتگوی جاری */
    fun questionFor(m: Msg): String? {
        val i = messages.indexOf(m); if (i <= 0) return history.firstOrNull { it.id == m.id }?.question
        return messages.subList(0, i).lastOrNull { it.user }?.text
    }

    fun clearChat() {
        messages.clear()
        viewModelScope.launch(Dispatchers.IO) { store.clearChat() }
    }

    /* ── تاریخچه ── */
    fun isFav(id: Long) = id != 0L && history.any { it.id == id && it.fav }
    fun toggleFav(id: Long) {
        val i = history.indexOfFirst { it.id == id }; if (i < 0) return
        history[i] = history[i].copy(fav = !history[i].fav); persistHistory()
    }
    fun deleteEntry(id: Long) { history.removeAll { it.id == id }; persistHistory() }
    /** همهٔ تاریخچه را پاک می‌کند جز پاسخ‌های نشان‌شده */
    fun clearHistory() { history.removeAll { !it.fav }; persistHistory() }
    fun clearFavorites() { for (i in history.indices) if (history[i].fav) history[i] = history[i].copy(fav = false); persistHistory() }

    /** یک پرسش و پاسخ قدیمی را در گفتگوی جاری باز می‌کند */
    fun reopen(e: QaEntry) {
        if (messages.any { it.id == e.id }) return
        messages += Msg(true, e.question, ts = e.ts, book = e.book)
        messages += Msg(false, e.answer, e.sources, ts = e.ts, book = e.book, id = e.id)
        persist()
    }

    /* ── تنظیمات ── */
    fun setTheme(mode: Int) { themeMode = mode; store.themeMode = mode }
    fun setAnswerFontSize(v: Float) { answerFont = v; store.answerFont = v }
    fun setReaderFontSize(v: Float) { readerFont = v; store.fontSize = v }
    fun finishOnboarding() { onboarded = true; store.onboarded = true }
    fun replayOnboarding() { onboarded = false; store.onboarded = false }

    /* ── جستجو ── */
    fun search() {
        val q = searchQuery.trim(); if (q.isEmpty()) return
        searching = true; searchError = null
        viewModelScope.launch {
            runCatching { Api.search(q, searchBook) }.onSuccess { hits = it; if (it.isEmpty()) searchError = "نتیجه‌ای پیدا نشد. کلمهٔ دیگری امتحان کنید." }
                .onFailure { hits = emptyList(); searchError = it.message }
            searching = false
        }
    }

    fun download(b: Book) {
        if (downloads.containsKey(b.id)) return
        downloads[b.id] = 0f
        viewModelScope.launch {
            runCatching { store.download(b) { p -> viewModelScope.launch { if (downloads.containsKey(b.id)) downloads[b.id] = p } } }
            downloads.remove(b.id); offlineTick++
        }
    }
    fun removeOffline(b: Book) { store.deleteOffline(b.id); offlineTick++ }
}
