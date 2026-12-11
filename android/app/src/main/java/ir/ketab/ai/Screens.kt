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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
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
fun String.faDigits() = map { if (it in '0'..'9') faDigits[it - '0'] else it }.joinToString("")

/** ساعت پیام به شکل ۰۹:۰۵ */
fun clock(ts: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = ts }
    return String.format(java.util.Locale.US, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)).faDigits()
}

@Composable
fun Header(title: String, subtitle: String? = null, action: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp, 14.dp, 12.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
        StarBadge(30.dp) { Icon(Icons.Rounded.AutoStories, null, tint = Ink, modifier = Modifier.size(15.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = TextHi)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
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
    var lastSize by remember { mutableIntStateOf(vm.messages.size) }
    LaunchedEffect(vm.messages.size, vm.thinking) {
        if (vm.messages.isNotEmpty() && (vm.messages.size > lastSize || vm.thinking)) list.animateScrollToItem(vm.messages.size)
        lastSize = vm.messages.size
    }
    var editing by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf<Int?>(null) }
    val atBottom by remember { derivedStateOf { val info = list.layoutInfo; val last = info.visibleItemsInfo.lastOrNull(); last == null || last.index >= info.totalItemsCount - 1 } }
    val send = { val e = editing; if (e != null) vm.editAt(e, input) else vm.ask(input); input = ""; editing = null }

    Column(Modifier.fillMaxSize().imePadding()) {
        Header("کتاب‌یار", "پاسخ از متن کتاب‌ها، با شماره صفحه") {
            if (vm.messages.isNotEmpty()) IconButton(onClick = vm::clearChat) { Icon(Icons.Rounded.AddComment, "گفتگوی تازه", tint = Gold) }
        }
        LaunchedEffect(Unit) { vm.refreshQuota() }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            ScopePicker(vm)
            Spacer(Modifier.width(8.dp))
            quotaLabel(vm.remaining)?.let { QuotaPill(it, vm.remaining == 0) }
        }
        Box(Modifier.weight(1f)) {
            if (vm.messages.isEmpty()) Welcome { input = it; vm.ask(it); input = "" }
            else LazyColumn(state = list, contentPadding = PaddingValues(16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(vm.messages) { i, m ->
                    Bubble(m, onDelete = { confirmDelete = i }, onEdit = if (m.user) ({ editing = i; input = m.text }) else null, open = open)
                }
                item { if (vm.thinking) Thinking() else Spacer(Modifier.height(4.dp)) }
            }
            if (vm.messages.isNotEmpty() && !atBottom) SmallFloatingActionButton(
                onClick = { scope.launch { list.animateScrollToItem(vm.messages.size) } },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                containerColor = Gold, contentColor = Ink, shape = CircleShape
            ) { Icon(Icons.Rounded.KeyboardArrowDown, "رفتن به پایین") }
        }
        confirmDelete?.let { i ->
            AlertDialog(onDismissRequest = { confirmDelete = null },
                title = { Text("حذف پیام") },
                text = { Text(if (vm.messages.getOrNull(i)?.user == true) "این پرسش و پاسخش حذف شود؟" else "این پاسخ حذف شود؟") },
                confirmButton = { TextButton(onClick = { vm.deleteAt(i); if (editing != null) { editing = null; input = "" }; confirmDelete = null }) { Text("حذف", color = Danger) } },
                dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("انصراف", color = Gold) } })
        }
        if (editing != null) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Edit, null, tint = Gold, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
            Text("ویرایش پرسش — با ارسال، پاسخ تازه گرفته می‌شود", color = Muted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { editing = null; input = "" }) { Text("لغو", color = Gold) }
        }
        Row(Modifier.padding(12.dp, 8.dp).goldOutline(28).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("سؤالت را بپرس…", color = Muted) },
                maxLines = 4, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }),
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Gold))
            val enabled = input.isNotBlank() && !vm.thinking
            Box(Modifier.size(46.dp).clip(CircleShape).background(if (enabled) GoldBrush else androidx.compose.ui.graphics.SolidColor(Color(0x22FFFFFF)))
                .clickable(enabled, onClickLabel = "ارسال پرسش") { send() }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.Send, "ارسال", tint = if (enabled) Ink else Muted)
            }
        }
    }
}

@Composable
private fun ScopePicker(vm: AppVM) {
    var open by remember { mutableStateOf(false) }
    Box {
        AssistChip(onClick = { open = true }, label = { Text(vm.scope?.let { vm.title(it) } ?: "همه کتاب‌ها", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp)) },
            leadingIcon = { Icon(Icons.Rounded.FilterList, "محدودهٔ پرسش", Modifier.size(18.dp), tint = Gold) },
            shape = RoundedCornerShape(14.dp),
            colors = AssistChipDefaults.assistChipColors(containerColor = Card, labelColor = TextHi), border = BorderStroke(1.dp, GoldLine))
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("همه کتاب‌ها") }, { vm.scope = null; open = false })
            vm.books.forEach { b -> DropdownMenuItem({ Text(b.title) }, { vm.scope = b.id; open = false }) }
        }
    }
}

@Composable
internal fun QuotaPill(text: String, empty: Boolean) {
    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(if (empty) Danger.copy(alpha = 0.12f) else Gold.copy(alpha = 0.10f))
        .border(1.dp, if (empty) Danger.copy(alpha = 0.4f) else GoldLine, RoundedCornerShape(14.dp)).padding(10.dp, 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Bolt, null, tint = if (empty) Danger else Gold, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = if (empty) Danger else GoldLight, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun Welcome(onPick: (String) -> Unit) {
    val t = rememberInfiniteTransition(label = "g")
    val glow by t.animateFloat(0.35f, 0.8f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "a")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(60000, easing = LinearEasing)), label = "s")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp, 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(20.dp))
        Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(170.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Gold.copy(alpha = glow * 0.35f), Color.Transparent))))
            androidx.compose.foundation.Canvas(Modifier.size(150.dp).rotate(spin)) {
                drawPath(starPath(center, size.minDimension / 2, 0.80f), GoldLine, style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()))
                drawCircle(GoldLine, size.minDimension / 2 * 0.70f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
            StarBadge(96.dp) { Icon(Icons.Rounded.AutoStories, null, tint = Ink, modifier = Modifier.size(40.dp)) }
        }
        Spacer(Modifier.height(16.dp))
        Text("از کتاب‌ها بپرس", style = MaterialTheme.typography.headlineMedium, color = TextHi)
        Text("هر پاسخ از متن کتاب‌های امام احمدالحسن ع و انصار ایشان ساخته می‌شود؛ با استدلال و شماره صفحه.",
            style = MaterialTheme.typography.bodyMedium, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        Ornament(Modifier.fillMaxWidth(0.6f).padding(vertical = 22.dp))
        Text("پرسش‌های پیشنهادی", color = Gold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
        suggestions.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).glass(18).clickable(onClickLabel = "پرسیدن") { onPick(s) }.padding(14.dp, 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(Gold.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Gold, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(s, color = TextHi, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronLeft, null, tint = Muted, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Bubble(m: Msg, onDelete: (() -> Unit)? = null, onEdit: (() -> Unit)? = null, open: (ReaderTarget) -> Unit) {
    val clip = LocalClipboardManager.current
    if (m.user) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.CenterVertically) {
        var menu by remember { mutableStateOf(false) }
        Box {
            Column(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)).background(GoldBrush)
                .combinedClickable(onClick = { menu = true }, onLongClick = { menu = true }, onClickLabel = "گزینه‌های پیام").padding(16.dp, 12.dp)) {
                Text(m.text, color = Ink, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                if (m.ts > 0) Text(clock(m.ts), color = Ink.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End))
            }
            DropdownMenu(menu, { menu = false }) {
                if (onEdit != null) DropdownMenuItem(text = { Text("ویرایش") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Text("کپی") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { menu = false; clip.setText(AnnotatedString(m.text)) })
                if (onDelete != null) DropdownMenuItem(text = { Text("حذف", color = Danger) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Danger) }, onClick = { menu = false; onDelete() })
            }
        }
    } else Column(Modifier.fillMaxWidth().goldOutline(22).drawBehind {
            drawRect(if (m.error) Danger else Gold, topLeft = androidx.compose.ui.geometry.Offset(size.width - 3.dp.toPx(), 0f), size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
        }.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (m.error) Icon(Icons.Rounded.ErrorOutline, null, tint = Danger, modifier = Modifier.size(20.dp))
            else StarBadge(20.dp) { Icon(Icons.Rounded.AutoAwesome, null, tint = Ink, modifier = Modifier.size(10.dp)) }
            Spacer(Modifier.width(8.dp))
            Text(if (m.error) "مشکلی پیش آمد" else "پاسخ از کتاب‌ها", color = if (m.error) Danger else Gold, style = MaterialTheme.typography.labelLarge)
            if (m.ts > 0) Text("  ·  ${clock(m.ts)}", color = Muted, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.weight(1f))
            if (!m.error) IconButton(onClick = { clip.setText(AnnotatedString(m.text)) }, Modifier.size(32.dp)) { Icon(Icons.Rounded.ContentCopy, "کپی", tint = Muted, modifier = Modifier.size(18.dp)) }
            if (onDelete != null) IconButton(onClick = onDelete, Modifier.size(32.dp)) { Icon(Icons.Rounded.DeleteOutline, "حذف", tint = Muted, modifier = Modifier.size(18.dp)) }
        }
        Spacer(Modifier.height(6.dp))
        SelectionContainer { Text(md(m.text), color = Color(0xFFEDEFF7), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 29.sp)) }
        if (m.sources.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Ornament(Modifier.fillMaxWidth().padding(bottom = 8.dp), color = Muted)
            Text("منابع — برای باز کردن لمس کن", color = Muted, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                m.sources.forEach { s ->
                    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x26E8B45A)).border(1.dp, Color(0x55E8B45A), RoundedCornerShape(14.dp))
                        .clickable(onClickLabel = "باز کردن ${s.title} صفحه ${s.page}") { open(ReaderTarget(s.book, s.page)) }.padding(12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bookmark, null, tint = Gold, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                        Text("${s.title} · ص ${s.page.fa()}", color = GoldLight, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Thinking() {
    val t = rememberInfiniteTransition(label = "t")
    Row(Modifier.goldOutline(22).padding(18.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    Row(Modifier.fillMaxWidth().background(Color(0xF20C1226)).padding(4.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.Canvas(Modifier.size(10.dp)) { drawPath(starPath(center, size.minDimension / 2), Gold) }
                        Spacer(Modifier.width(8.dp))
                        Text(author, color = Gold, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f, false))
                        Text("  ${list.size.fa()} کتاب", color = Muted, style = MaterialTheme.typography.labelMedium)
                    }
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
    Row(Modifier.fillMaxWidth().glass(22).clickable(onClickLabel = "خواندن ${b.title}") { open(ReaderTarget(b.id, vm.store.lastPage(b.id))) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        BookCover(b, Modifier.size(66.dp, 92.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(b.title, color = TextHi, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Text(if (last > 1) "ادامه از صفحه ${last.fa()} از ${b.pages.fa()}" else "${b.pages.fa()} صفحه", color = if (last > 1) GoldLight else Muted, style = MaterialTheme.typography.labelMedium)
            if (last > 1 && prog == null) LinearProgressIndicator({ last / b.pages.coerceAtLeast(1).toFloat() }, Modifier.fillMaxWidth().padding(top = 8.dp).height(3.dp).clip(CircleShape), color = Gold, trackColor = Color(0x1FFFFFFF), drawStopIndicator = {})
            if (prog != null) LinearProgressIndicator({ prog }, Modifier.fillMaxWidth().padding(top = 8.dp).clip(CircleShape), color = Gold, trackColor = Color(0x22FFFFFF))
        }
        when {
            prog != null -> Text("${(prog * 100).toInt().fa()}٪", color = Gold, style = MaterialTheme.typography.labelMedium)
            offline -> IconButton(onClick = { vm.removeOffline(b) }) { Icon(Icons.Rounded.DownloadDone, "حذف نسخه آفلاین", tint = Color(0xFF7BE0A0)) }
            else -> IconButton(onClick = { vm.download(b) }) { Icon(Icons.Rounded.CloudDownload, "دانلود آفلاین", tint = Muted) }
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

/** جلد کتاب: گرادیان عمیق، قاب طلایی دوخطه، ستارهٔ بالا و عنوان */
@Composable
fun BookCover(b: Book, modifier: Modifier = Modifier) {
    val cols = coverColors(b.id)
    Box(modifier.clip(RoundedCornerShape(4.dp, 10.dp, 10.dp, 4.dp)).background(Brush.linearGradient(cols)).drawBehind {
        val pad = 5.dp.toPx(); val sw = 0.8.dp.toPx()
        drawRect(Gold.copy(alpha = 0.55f), androidx.compose.ui.geometry.Offset(pad, pad), androidx.compose.ui.geometry.Size(size.width - 2 * pad, size.height - 2 * pad), style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
        val p2 = pad + 2.5.dp.toPx()
        drawRect(Gold.copy(alpha = 0.25f), androidx.compose.ui.geometry.Offset(p2, p2), androidx.compose.ui.geometry.Size(size.width - 2 * p2, size.height - 2 * p2), style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
        drawPath(starPath(androidx.compose.ui.geometry.Offset(size.width / 2, size.height * 0.24f), size.width * 0.13f), GoldBrush)
        drawRect(Color.Black.copy(alpha = 0.25f), androidx.compose.ui.geometry.Offset(size.width - 3.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
    }, contentAlignment = Alignment.Center) {
        Text(coverTitle(b.title), color = GoldLight,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 13.sp), textAlign = TextAlign.Center,
            maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 9.dp, end = 9.dp, top = 22.dp))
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
        Row(Modifier.padding(16.dp, 4.dp).goldOutline(26).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = Gold)
            TextField(vm.searchQuery, { vm.searchQuery = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("مثلاً: عاشورا، تیمم، زکات", color = Muted) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { vm.search() }),
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Gold))
            if (vm.searching) CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp), color = Gold, strokeWidth = 2.dp)
        }
        vm.searchError?.let { Text(it, color = Muted, modifier = Modifier.padding(20.dp)) }
        if (vm.hits.isEmpty() && vm.searchError == null && !vm.searching) Column(Modifier.fillMaxWidth().padding(top = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            StarBadge(72.dp, Modifier.alpha(0.9f)) { Icon(Icons.Rounded.Search, null, tint = Ink, modifier = Modifier.size(30.dp)) }
            Spacer(Modifier.height(16.dp))
            Text("در ${vm.books.sumOf { it.pages }.fa()} صفحه جستجو کن", color = TextHi, style = MaterialTheme.typography.titleMedium)
            Text("کلمه یا عبارت را بنویس؛ نتیجه‌ها با شماره صفحه می‌آیند.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(vm.hits) { h ->
                Column(Modifier.fillMaxWidth().glass(18).clickable(onClickLabel = "باز کردن صفحه") { open(ReaderTarget(h.book, h.page, vm.searchQuery)) }.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bookmark, null, tint = Gold, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                        Text(h.title, color = Gold, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("ص ${h.page.fa()}", color = GoldLight, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Gold.copy(alpha = 0.12f)).padding(8.dp, 2.dp))
                    }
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
    val bg = if (sepia) Color(0xFFF5EDDA) else Color(0xFF0D1228)
    val fg = if (sepia) Color(0xFF3B2F20) else Color(0xFFE6E8F2)
    val cur = pager.currentPage + 1
    LaunchedEffect(cur) { vm.store.setLastPage(t.book, cur) }

    Column(Modifier.fillMaxSize().background(bg).starPattern(alpha = if (sepia) 0.05f else 0.03f)) {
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
