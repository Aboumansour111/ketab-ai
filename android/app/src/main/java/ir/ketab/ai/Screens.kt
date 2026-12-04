package ir.ketab.ai

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable

private val faDigits = "۰۱۲۳۴۵۶۷۸۹"
fun Int.fa() = toString().map { if (it.isDigit()) faDigits[it - '0'] else it }.joinToString("")

@Composable
fun Header(title: String, subtitle: String? = null, action: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Muted) }
        }
        action()
    }
}

/* ───────────── پرسش ───────────── */
private val suggestions = listOf("چرا امام حسین به عراق رفت؟", "احکام تیمم چیست؟", "زکات به چه چیزهایی تعلق می‌گیرد؟", "نقش حضرت زینب در کربلا چه بود؟", "بچه ۱۴ ساله باید نماز بخواند؟")

@Composable
fun AskScreen(vm: AppVM, open: (ReaderTarget) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(vm.messages.size, vm.thinking) { if (vm.messages.isNotEmpty()) list.animateScrollToItem(vm.messages.size) }
    val send = { vm.ask(input); input = "" }

    Column(Modifier.fillMaxSize().imePadding()) {
        Header("کتاب‌یار", "پاسخ از متن کتاب‌ها، با شماره صفحه") {
            if (vm.messages.isNotEmpty()) IconButton(onClick = vm::clearChat) { Icon(Icons.Rounded.AddComment, "گفتگوی تازه", tint = Gold) }
        }
        ScopePicker(vm)
        Box(Modifier.weight(1f)) {
            if (vm.messages.isEmpty()) Welcome { input = it; vm.ask(it); input = "" }
            else LazyColumn(state = list, contentPadding = PaddingValues(16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(vm.messages) { m -> Bubble(m, vm, open) }
                item { if (vm.thinking) Thinking() else Spacer(Modifier.height(4.dp)) }
            }
        }
        Row(Modifier.padding(12.dp, 8.dp).glass(28).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("سؤالت را بپرس…", color = Muted) },
                maxLines = 4, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }),
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Gold))
            val enabled = input.isNotBlank() && !vm.thinking
            Box(Modifier.size(46.dp).clip(CircleShape).background(if (enabled) GoldBrush else androidx.compose.ui.graphics.SolidColor(Color(0x22FFFFFF)))
                .clickable(enabled) { send() }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.Send, "ارسال", tint = if (enabled) Ink else Muted)
            }
        }
    }
}

@Composable
private fun ScopePicker(vm: AppVM) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = 16.dp)) {
        AssistChip(onClick = { open = true }, label = { Text(vm.scope?.let { vm.title(it) } ?: "همه کتاب‌ها", maxLines = 1) },
            leadingIcon = { Icon(Icons.Rounded.FilterList, null, Modifier.size(18.dp), tint = Gold) },
            colors = AssistChipDefaults.assistChipColors(containerColor = Glass, labelColor = Color.White), border = BorderStroke(1.dp, Color(0x22FFFFFF)))
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("همه کتاب‌ها") }, { vm.scope = null; open = false })
            vm.books.forEach { b -> DropdownMenuItem({ Text(b.title) }, { vm.scope = b.id; open = false }) }
        }
    }
}

@Composable
private fun Welcome(onPick: (String) -> Unit) {
    val glow by rememberInfiniteTransition(label = "g").animateFloat(0.6f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "a")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(28.dp))
        Box(Modifier.size(96.dp).scale(glow).clip(CircleShape).background(GoldBrush), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.AutoStories, null, tint = Ink, modifier = Modifier.size(48.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("از کتاب‌ها بپرس", style = MaterialTheme.typography.headlineMedium, color = Color.White)
        Text("هر پاسخ از متن کتاب‌های امام احمدالحسن ع و انصار ایشان ساخته می‌شود؛ با استدلال و شماره صفحه.",
            style = MaterialTheme.typography.bodyMedium, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(28.dp))
        suggestions.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).glass(18).clickable { onPick(s) }.padding(16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bolt, null, tint = Gold, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
                Text(s, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Bubble(m: Msg, vm: AppVM, open: (ReaderTarget) -> Unit) {
    val clip = LocalClipboardManager.current
    if (m.user) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Text(m.text, Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)).background(GoldBrush).padding(16.dp, 12.dp),
            color = Ink, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
    } else Column(Modifier.fillMaxWidth().glass(22).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (m.error) Icons.Rounded.ErrorOutline else Icons.Rounded.AutoAwesome, null, tint = if (m.error) Color(0xFFFF8A80) else Gold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (m.error) "مشکلی پیش آمد" else "پاسخ از کتاب‌ها", color = if (m.error) Color(0xFFFF8A80) else Gold, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.weight(1f))
            if (!m.error) IconButton(onClick = { clip.setText(AnnotatedString(m.text)) }, Modifier.size(32.dp)) { Icon(Icons.Rounded.ContentCopy, "کپی", tint = Muted, modifier = Modifier.size(18.dp)) }
        }
        Spacer(Modifier.height(6.dp))
        SelectionContainer { Text(md(m.text), color = Color(0xFFEDEFF7), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 29.sp)) }
        if (m.sources.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("منابع — برای باز کردن لمس کن", color = Muted, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                m.sources.forEach { s ->
                    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x26E8B45A)).border(1.dp, Color(0x55E8B45A), RoundedCornerShape(14.dp))
                        .clickable { open(ReaderTarget(s.book, s.page)) }.padding(12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bookmark, null, tint = Gold, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                        Text("${s.title} · ص ${s.page.fa()}", color = GoldLight, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Thinking() {
    val t = rememberInfiniteTransition(label = "t")
    Row(Modifier.glass(22).padding(18.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600, delayMillis = i * 180), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.padding(3.dp).size(9.dp).clip(CircleShape).background(Gold.copy(alpha = a)))
        }
        Spacer(Modifier.width(10.dp)); Text("در حال جستجو در کتاب‌ها…", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

/* ───────────── کتابخانه ───────────── */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(vm: AppVM, open: (ReaderTarget) -> Unit) {
    val tick = vm.offlineTick
    var filter by rememberSaveable { mutableStateOf("") }
    val shown = vm.books.filter { filter.isBlank() || it.title.contains(filter.trim()) }
    val groups = shown.groupBy { it.author.ifBlank { "سایر" } }.toSortedMap(compareBy<String> { if (it.contains("احمدالحسن")) 0 else 1 }.thenBy { it })
    Column(Modifier.fillMaxSize()) {
        Header("کتابخانه", "${vm.books.size.fa()} کتاب · ${vm.books.sumOf { it.pages }.fa()} صفحه") {
            IconButton(onClick = { vm.refreshBooks() }) { Icon(Icons.Rounded.Refresh, "بروزرسانی", tint = Gold) }
        }
        Row(Modifier.padding(16.dp, 0.dp, 16.dp, 8.dp).glass(24).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = Muted)
            TextField(filter, { filter = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("جستجوی نام کتاب", color = Muted) },
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Gold))
        }
        vm.booksError?.let { Text(it, color = Color(0xFFFF8A80), modifier = Modifier.padding(20.dp)) }
        LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            groups.forEach { (author, list) ->
                stickyHeader(key = "h_$author") {
                    Text("$author · ${list.size.fa()} کتاب", color = Gold, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.fillMaxWidth().background(Color(0xF00E1430)).padding(4.dp, 8.dp))
                }
                items(list, key = { it.id }) { b -> BookRow(vm, b, tick, open) }
            }
        }
    }
}

@Composable
private fun BookRow(vm: AppVM, b: Book, tick: Int, open: (ReaderTarget) -> Unit) {
    val offline = remember(tick, b.id) { vm.store.isOffline(b.id) }
    val prog = vm.downloads[b.id]
    val last = remember(b.id, tick) { vm.store.lastPage(b.id) }
    Row(Modifier.fillMaxWidth().glass(22).clickable { open(ReaderTarget(b.id, vm.store.lastPage(b.id))) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.dp, 88.dp).clip(RoundedCornerShape(10.dp)).background(coverBrush(b.id)).border(1.dp, Color(0x33E8B45A), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Text(b.title.substringBefore('،').substringBefore(" - ").take(22), color = GoldLight, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.padding(4.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(b.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Text(if (last > 1) "ادامه از صفحه ${last.fa()} از ${b.pages.fa()}" else "${b.pages.fa()} صفحه", color = GoldLight, style = MaterialTheme.typography.labelMedium)
            if (prog != null) LinearProgressIndicator({ prog }, Modifier.fillMaxWidth().padding(top = 8.dp).clip(CircleShape), color = Gold, trackColor = Color(0x22FFFFFF))
        }
        when {
            prog != null -> Text("${(prog * 100).toInt().fa()}٪", color = Gold, style = MaterialTheme.typography.labelMedium)
            offline -> IconButton(onClick = { vm.removeOffline(b) }) { Icon(Icons.Rounded.DownloadDone, "حذف نسخه آفلاین", tint = Color(0xFF7BE0A0)) }
            else -> IconButton(onClick = { vm.download(b) }) { Icon(Icons.Rounded.CloudDownload, "دانلود آفلاین", tint = Muted) }
        }
    }
}

/* ───────────── جستجو ───────────── */
fun highlight(text: String, q: String): AnnotatedString {
    val words = q.split(' ', '‌').filter { it.length > 1 }
    return buildAnnotatedString {
        append(text)
        words.forEach { w -> var i = text.indexOf(w); while (i >= 0) { addStyle(SpanStyle(color = Ink, background = GoldLight, fontWeight = FontWeight.Bold), i, i + w.length); i = text.indexOf(w, i + w.length) } }
    }
}

@Composable
fun SearchScreen(vm: AppVM, open: (ReaderTarget) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Header("جستجو", "جستجوی کلمه در همه کتاب‌ها — رایگان و بدون سهمیه")
        Row(Modifier.padding(16.dp, 4.dp).glass(26).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = Gold)
            TextField(vm.searchQuery, { vm.searchQuery = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("مثلاً: عاشورا، تیمم، زکات", color = Muted) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { vm.search() }),
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Gold))
            if (vm.searching) CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp), color = Gold, strokeWidth = 2.dp)
        }
        vm.searchError?.let { Text(it, color = Muted, modifier = Modifier.padding(20.dp)) }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(vm.hits) { h ->
                Column(Modifier.fillMaxWidth().glass(18).clickable { open(ReaderTarget(h.book, h.page, vm.searchQuery)) }.padding(14.dp)) {
                    Text("${h.title} · صفحه ${h.page.fa()}", color = Gold, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(highlight(h.text, vm.searchQuery), color = Color(0xFFDDE1EE), style = MaterialTheme.typography.bodyMedium, maxLines = 5, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/* ───────────── کتاب‌خوان ───────────── */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(vm: AppVM, t: ReaderTarget, close: () -> Unit) {
    val book = vm.books.firstOrNull { it.id == t.book }
    val count = book?.pages ?: 1
    val pager = rememberPagerState(initialPage = (t.page - 1).coerceIn(0, count - 1)) { count }
    val scope = rememberCoroutineScope()
    var font by remember { mutableFloatStateOf(vm.store.fontSize) }
    var sepia by remember { mutableStateOf(vm.store.sepia) }
    var marks by remember { mutableStateOf(vm.store.bookmarks(t.book)) }
    var showJump by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val bg = if (sepia) Color(0xFFF4ECD8) else Color(0xFF0E1328)
    val fg = if (sepia) Color(0xFF3B2F20) else Color(0xFFE6E8F2)
    val cur = pager.currentPage + 1
    LaunchedEffect(cur) { vm.store.setLastPage(t.book, cur) }

    Column(Modifier.fillMaxSize().background(bg)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = close) { Icon(Icons.Rounded.Close, "بستن", tint = fg) }
            Column(Modifier.weight(1f)) {
                Text(book?.title ?: "", color = fg, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("صفحه ${cur.fa()} از ${count.fa()}", color = fg.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = { vm.store.toggleBookmark(t.book, cur); marks = vm.store.bookmarks(t.book) }) {
                Icon(if (cur in marks) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "نشانک", tint = Gold)
            }
            IconButton(onClick = { showJump = true }) { Icon(Icons.Rounded.Tag, "رفتن به صفحه", tint = fg) }
            IconButton(onClick = { showSettings = true }) { Icon(Icons.Rounded.TextFields, "تنظیمات متن", tint = fg) }
        }
        LinearProgressIndicator({ cur / count.toFloat() }, Modifier.fillMaxWidth().height(2.dp), color = Gold, trackColor = fg.copy(alpha = 0.1f))
        HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { idx ->
            val p = idx + 1
            var pg by remember(p) { mutableStateOf<Page?>(null) }
            var err by remember(p) { mutableStateOf<String?>(null) }
            LaunchedEffect(p) { runCatching { vm.store.page(t.book, p) }.onSuccess { pg = it }.onFailure { err = it.message } }
            Box(Modifier.fillMaxSize()) {
                when {
                    err != null -> Text(err!!, color = fg, modifier = Modifier.align(Alignment.Center).padding(24.dp), textAlign = TextAlign.Center)
                    pg == null -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Gold)
                    else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp, 16.dp, 22.dp, 40.dp)) {
                        val page = pg!!
                        if (page.chapter.isNotBlank()) {
                            Text(page.chapter, color = Gold, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Gold.copy(alpha = 0.12f)).padding(10.dp, 4.dp))
                            Spacer(Modifier.height(12.dp))
                        }
                        SelectionContainer {
                            Text(if (t.highlight != null && p == t.page) highlight(page.text, t.highlight) else AnnotatedString(page.text.ifBlank { "(این صفحه متنی ندارد)" }),
                                color = fg, style = MaterialTheme.typography.bodyLarge.copy(fontSize = font.sp, lineHeight = (font * 1.85f).sp), textAlign = TextAlign.Justify)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }, enabled = cur > 1) { Icon(Icons.Rounded.ChevronRight, null, tint = Gold); Text("قبلی", color = Gold) }
            if (marks.isNotEmpty()) Text("${marks.size.fa()} نشانک", color = fg.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.clickable { showJump = true })
            TextButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, enabled = cur < count) { Text("بعدی", color = Gold); Icon(Icons.Rounded.ChevronLeft, null, tint = Gold) }
        }
    }

    if (showJump) {
        var v by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showJump = false }, containerColor = Night,
            title = { Text("رفتن به صفحه") },
            text = {
                Column {
                    OutlinedTextField(v, { s -> v = s.filter { it.isDigit() } }, singleLine = true, label = { Text("شماره صفحه (۱ تا ${count.fa()})") },
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    if (marks.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp)); Text("نشانک‌ها", color = Gold, style = MaterialTheme.typography.labelLarge)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            marks.sorted().forEach { m -> SuggestionChip({ scope.launch { pager.scrollToPage(m - 1) }; showJump = false }, { Text("ص ${m.fa()}") }) }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ v.toIntOrNull()?.let { n -> scope.launch { pager.scrollToPage((n - 1).coerceIn(0, count - 1)) } }; showJump = false }) { Text("برو") } },
            dismissButton = { TextButton({ showJump = false }) { Text("انصراف") } })
    }
    if (showSettings) ModalBottomSheet(onDismissRequest = { showSettings = false }, containerColor = Night) {
        Column(Modifier.padding(24.dp, 0.dp, 24.dp, 32.dp)) {
            Text("اندازه متن", style = MaterialTheme.typography.titleMedium)
            Slider(font, { font = it; vm.store.fontSize = it }, valueRange = 14f..30f, colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("حالت کاغذی (روشن)", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(sepia, { sepia = it; vm.store.sepia = it }, colors = SwitchDefaults.colors(checkedTrackColor = Gold))
            }
        }
    }
}
