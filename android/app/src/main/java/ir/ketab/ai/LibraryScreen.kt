package ir.ketab.ai

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** جستجوی نام کتاب بدون حساسیت به «ی/ك» عربی و نیم‌فاصله */
fun normFa(s: String) = s.replace('ي', 'ی').replace('ك', 'ک').replace("\u200c", " ").replace("ـ", "").trim()

fun filterBooks(books: List<Book>, query: String, author: String?, offlineOnly: Boolean, isOffline: (String) -> Boolean): List<Book> {
    val q = normFa(query)
    return books.filter { b ->
        (q.isEmpty() || normFa(b.title).contains(q) || normFa(b.author).contains(q)) &&
            (author == null || b.author.ifBlank { "سایر" } == author) && (!offlineOnly || isOffline(b.id))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(vm: AppVM, open: (ReaderTarget) -> Unit, askAbout: (Book) -> Unit) {
    val tick = vm.offlineTick
    var filter by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf<String?>(null) }
    var offlineOnly by rememberSaveable { mutableStateOf(false) }
    val authors = remember(vm.books) { vm.books.map { it.author.ifBlank { "سایر" } }.distinct() }
    val shown = remember(vm.books, filter, author, offlineOnly, tick) { filterBooks(vm.books, filter, author, offlineOnly) { vm.store.isOffline(it) } }
    val groups = shown.groupBy { it.author.ifBlank { "سایر" } }.toSortedMap(compareBy<String> { if (it.contains("احمدالحسن")) 0 else 1 }.thenBy { it })
    val c = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize()) {
        Header("کتابخانه", if (vm.books.isEmpty()) "فهرست کتاب‌ها" else "${vm.books.size.fa()} کتاب · ${vm.books.sumOf { it.pages }.fa()} صفحه", Icons.Rounded.LibraryBooks) {
            IconButton(onClick = { vm.refreshBooks() }, enabled = !vm.booksLoading) {
                if (vm.booksLoading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Refresh, "به‌روزرسانی", tint = c.primary)
            }
        }
        SearchField(filter, { filter = it }, "جستجوی نام کتاب یا نویسنده", Modifier.padding(16.dp, 0.dp, 16.dp, 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(author == null && !offlineOnly, { author = null; offlineOnly = false }, { Text("همه") })
            FilterChip(offlineOnly, { offlineOnly = !offlineOnly }, { Text("آفلاین") }, leadingIcon = { Icon(Icons.Rounded.DownloadDone, null, Modifier.size(16.dp)) })
            if (authors.size > 1) authors.forEach { a -> FilterChip(author == a, { author = if (author == a) null else a }, { Text(a, maxLines = 1) }) }
        }
        Spacer(Modifier.height(4.dp))
        when {
            vm.books.isEmpty() && vm.booksError != null -> Column(Modifier.padding(16.dp)) {
                ErrorCard(vm.booksError!!, offline = true) { vm.refreshBooks() }
            }
            vm.books.isEmpty() -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { repeat(5) { BookRowSkeleton() } }
            shown.isEmpty() -> EmptyState(Icons.Rounded.SearchOff, "کتابی پیدا نشد", "عبارت یا فیلتر دیگری را امتحان کنید.") {
                TextButton({ filter = ""; author = null; offlineOnly = false }) { Text("پاک کردن فیلترها") }
            }
            else -> LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                groups.forEach { (au, list) ->
                    stickyHeader(key = "h_$au") {
                        Row(Modifier.fillMaxWidth().background(c.background.copy(alpha = 0.96f)).padding(4.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SectionTitle(au, Modifier.weight(1f, false))
                            Text("  ${list.size.fa()} کتاب", color = c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    items(list, key = { it.id }) { b -> Box(Modifier.animateItem()) { BookRow(vm, b, tick, open, askAbout) } }
                }
            }
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, onSearch: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().panel(24, c.surfaceContainerLowest).padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Search, null, tint = c.onSurfaceVariant)
        TextField(value, onChange, Modifier.weight(1f), singleLine = true, placeholder = { Text(hint, color = c.onSurfaceVariant) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = if (onSearch != null) androidx.compose.ui.text.input.ImeAction.Search else androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onSearch?.invoke() }),
            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
        if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "پاک کردن", tint = c.onSurfaceVariant) }
        trailing()
    }
}

@Composable
private fun BookRow(vm: AppVM, b: Book, tick: Int, open: (ReaderTarget) -> Unit, askAbout: (Book) -> Unit) {
    val offline = remember(tick, b.id) { vm.store.isOffline(b.id) }
    val prog = vm.downloads[b.id]
    val last = remember(b.id, tick) { vm.store.lastPage(b.id) }
    val c = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().panel(22).clickable(onClickLabel = "خواندن ${b.title}") { open(ReaderTarget(b.id, vm.store.lastPage(b.id))) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        BookCover(b, Modifier.size(62.dp, 88.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(b.title, color = c.onSurface, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (b.author.isNotBlank()) Text(b.author, color = c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (last > 1) "ادامه از صفحهٔ ${last.fa()} از ${b.pages.fa()}" else "${b.pages.fa()} صفحه",
                    color = if (last > 1) c.primary else c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                if (offline) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.OfflinePin, "آفلاین", Modifier.size(14.dp), tint = extras.success) }
            }
            if (prog != null) LinearProgressIndicator({ prog }, Modifier.fillMaxWidth().padding(top = 8.dp).clip(CircleShape))
            else if (last > 1) LinearProgressIndicator({ last / b.pages.coerceAtLeast(1).toFloat() }, Modifier.fillMaxWidth().padding(top = 8.dp).height(3.dp).clip(CircleShape),
                trackColor = c.surfaceContainerHighest, drawStopIndicator = {})
        }
        Box {
            if (prog != null) Text("${(prog * 100).toInt().fa()}٪", color = c.primary, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(8.dp))
            else IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "گزینه‌ها", tint = c.onSurfaceVariant) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("پرسش از این کتاب") }, { menu = false; askAbout(b) }, leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null) })
                DropdownMenuItem({ Text("خواندن از ابتدا") }, { menu = false; open(ReaderTarget(b.id, 1)) }, leadingIcon = { Icon(Icons.Rounded.FirstPage, null) })
                if (offline) DropdownMenuItem({ Text("حذف نسخهٔ آفلاین") }, { menu = false; vm.removeOffline(b) }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) })
                else DropdownMenuItem({ Text("دانلود برای خواندن آفلاین") }, { menu = false; vm.download(b) }, leadingIcon = { Icon(Icons.Rounded.CloudDownload, null) })
            }
        }
    }
}

/** عنوان کوتاه روی جلد: بخش اول عنوان، بدون شکستن وسط کلمه */
fun coverTitle(title: String, max: Int = 22): String {
    val head = title.substringBefore('،').substringBefore(" - ").trim()
    if (head.length <= max) return head
    val out = StringBuilder()
    for (w in head.split(' ')) { if (out.length + w.length + 1 > max) break; if (out.isNotEmpty()) out.append(' '); out.append(w) }
    return if (out.isEmpty()) head.take(max) else out.toString() + "…"
}

/** جلدهای کتاب: پالت‌های چرمی گرم و عمیق، با قاب طلایی */
private val coverPalettes = listOf(
    listOf(Color(0xFF7A2E3B), Color(0xFF3A0F18)), listOf(Color(0xFF2F5D57), Color(0xFF0E2724)),
    listOf(Color(0xFF3F4A7A), Color(0xFF151A36)), listOf(Color(0xFF8A5A1E), Color(0xFF3A2208)),
    listOf(Color(0xFF3D6A3F), Color(0xFF122613)), listOf(Color(0xFF5B3A6E), Color(0xFF221330)))
fun coverColors(id: String) = coverPalettes[(id.hashCode() and 0x7fffffff) % coverPalettes.size]

/** جلد کتاب: گرادیان عمیق، قاب طلایی دوخطه، ستارهٔ بالا و عنوان */
@Composable
fun BookCover(b: Book, modifier: Modifier = Modifier) {
    val cols = coverColors(b.id)
    Box(modifier.clip(RoundedCornerShape(4.dp, 10.dp, 10.dp, 4.dp)).background(Brush.linearGradient(cols)).drawBehind {
        val pad = 5.dp.toPx(); val sw = 0.8.dp.toPx()
        drawRect(Gold.copy(alpha = 0.55f), Offset(pad, pad), Size(size.width - 2 * pad, size.height - 2 * pad), style = Stroke(sw))
        val p2 = pad + 2.5.dp.toPx()
        drawRect(Gold.copy(alpha = 0.25f), Offset(p2, p2), Size(size.width - 2 * p2, size.height - 2 * p2), style = Stroke(sw))
        drawPath(starPath(Offset(size.width / 2, size.height * 0.24f), size.width * 0.13f), GoldBrush)
        drawRect(Color.Black.copy(alpha = 0.25f), Offset(size.width - 3.dp.toPx(), 0f), Size(3.dp.toPx(), size.height))
    }, contentAlignment = Alignment.Center) {
        Text(coverTitle(b.title), color = GoldLight,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 13.sp), textAlign = TextAlign.Center,
            maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 9.dp, end = 9.dp, top = 22.dp))
    }
}
