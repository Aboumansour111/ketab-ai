package ir.ketab.ai

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

data class Msg(val user: Boolean, val text: String, val sources: List<Source> = emptyList(), val error: Boolean = false, val cached: Boolean = false)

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

    init { refreshBooks() }

    fun refreshBooks() = viewModelScope.launch {
        runCatching { Api.books() }.onSuccess { store.syncVersions(it); books = it; store.saveBooks(it); booksError = null; offlineTick++ }
            .onFailure { if (books.isEmpty()) booksError = it.message }
    }
    fun title(id: String) = books.firstOrNull { it.id == id }?.title ?: id

    fun ask(q: String) {
        val t = q.trim(); if (t.isEmpty() || thinking) return
        messages += Msg(true, t); thinking = true
        viewModelScope.launch {
            runCatching { Api.ask(t, scope) }
                .onSuccess { r -> messages += Msg(false, r.answer, r.sources.distinctBy { it.book to it.page }, cached = r.cached); r.remaining?.let { remaining = it } }
                .onFailure { messages += Msg(false, it.message ?: "خطا", error = true) }
            thinking = false
        }
    }
    fun clearChat() = messages.clear()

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
