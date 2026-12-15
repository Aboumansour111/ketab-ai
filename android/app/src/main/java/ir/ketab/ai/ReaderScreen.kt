package ir.ketab.ai

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

data class ReaderTarget(val book: String, val page: Int, val highlight: String? = null)

/** پیش‌نمایش یک منبع: متن همان صفحه از /books/{id}/pages، با دکمهٔ باز کردن در کتاب‌خوان */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceSheet(vm: AppVM, s: Source, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var page by remember(s) { mutableStateOf<Page?>(null) }
    var err by remember(s) { mutableStateOf<String?>(null) }
    var attempt by remember(s) { mutableIntStateOf(0) }
    LaunchedEffect(s, attempt) { err = null; runCatching { vm.store.page(s.book, s.page) }.onSuccess { page = it }.onFailure { err = it.message } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false), containerColor = c.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(20.dp, 0.dp, 20.dp, 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BookCover(Book(s.book, s.title, pages = 0), Modifier.size(40.dp, 56.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.title, style = MaterialTheme.typography.titleMedium, color = c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("صفحهٔ ${s.page.fa()}", style = MaterialTheme.typography.labelLarge, color = c.primary)
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 420.dp).clip(RoundedCornerShape(18.dp)).background(extras.paper).padding(16.dp)) {
                when {
                    err != null -> ErrorCard(err!!, offline = true) { attempt++ }
                    page == null -> Column { repeat(5) { Box(Modifier.fillMaxWidth(if (it == 4) 0.6f else 1f).height(12.dp).shimmer(6)); Spacer(Modifier.height(10.dp)) } }
                    else -> SelectionContainer {
                        Text(page!!.text.ifBlank { "(این صفحه متنی ندارد)" }, Modifier.verticalScroll(rememberScrollState()), color = extras.ink,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = (vm.readerFont - 2).sp, lineHeight = ((vm.readerFont - 2) * 1.8f).sp), textAlign = TextAlign.Justify)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(onClick = onOpen, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Rounded.AutoStories, null); Spacer(Modifier.width(8.dp)); Text("باز کردن در کتاب‌خوان")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(vm: AppVM, t: ReaderTarget, close: () -> Unit) {
    val book = vm.books.firstOrNull { it.id == t.book }
    val count = (book?.pages ?: t.page).coerceAtLeast(1)
    val pager = rememberPagerState(initialPage = (t.page - 1).coerceIn(0, count - 1)) { count }
    val scope = rememberCoroutineScope()
    var sepia by remember { mutableStateOf(vm.store.sepia) }
    var marks by remember { mutableStateOf(vm.store.bookmarks(t.book)) }
    var showJump by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    val bg = if (sepia) Color(0xFFF4EAD5) else c.surface
    val fg = if (sepia) Color(0xFF3B2F20) else c.onSurface
    val accent = if (sepia) Color(0xFF7A2E3B) else c.primary
    val cur = pager.currentPage + 1
    LaunchedEffect(cur) { vm.store.setLastPage(t.book, cur) }
    val progress by animateFloatAsState(cur / count.toFloat(), label = "p")

    Column(Modifier.fillMaxSize().background(bg).starPattern(Gold, alpha = 0.04f)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = close) { Icon(Icons.Rounded.Close, "بستن", tint = fg) }
            Column(Modifier.weight(1f)) {
                Text(book?.title ?: "", color = fg, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("صفحهٔ ${cur.fa()} از ${count.fa()}", color = fg.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = { vm.store.toggleBookmark(t.book, cur); marks = vm.store.bookmarks(t.book) }) {
                Icon(if (cur in marks) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "نشانک صفحه", tint = extras.gold)
            }
            IconButton(onClick = { showJump = true }) { Icon(Icons.Rounded.Tag, "رفتن به صفحه", tint = fg) }
            IconButton(onClick = { showSettings = true }) { Icon(Icons.Rounded.TextFields, "تنظیمات متن", tint = fg) }
        }
        LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().height(2.dp), color = accent, trackColor = fg.copy(alpha = 0.08f), drawStopIndicator = {})
        HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { idx ->
            val p = idx + 1
            var pg by remember(p) { mutableStateOf<Page?>(null) }
            var err by remember(p) { mutableStateOf<String?>(null) }
            var attempt by remember(p) { mutableIntStateOf(0) }
            LaunchedEffect(p, attempt) { err = null; runCatching { vm.store.page(t.book, p) }.onSuccess { pg = it }.onFailure { err = it.message } }
            Box(Modifier.fillMaxSize()) {
                when {
                    err != null -> ErrorCard(err!!, offline = true, modifier = Modifier.align(Alignment.Center).padding(24.dp)) { attempt++ }
                    pg == null -> Column(Modifier.fillMaxWidth().padding(22.dp, 24.dp)) {
                        repeat(9) { Box(Modifier.fillMaxWidth(if (it % 4 == 3) 0.55f else 1f).height(14.dp).shimmer(6)); Spacer(Modifier.height(14.dp)) }
                    }
                    else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp, 16.dp, 22.dp, 40.dp)) {
                        val page = pg!!
                        if (page.chapter.isNotBlank()) {
                            Text(page.chapter, color = accent, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.10f)).padding(10.dp, 4.dp))
                            Spacer(Modifier.height(12.dp))
                        }
                        SelectionContainer {
                            Text(if (t.highlight != null && p == t.page) highlight(page.text, t.highlight) else AnnotatedString(page.text.ifBlank { "(این صفحه متنی ندارد)" }),
                                color = fg, style = MaterialTheme.typography.bodyLarge.copy(fontSize = vm.readerFont.sp, lineHeight = (vm.readerFont * 1.85f).sp), textAlign = TextAlign.Justify)
                        }
                        Ornament(Modifier.fillMaxWidth(0.5f).align(Alignment.CenterHorizontally).padding(top = 28.dp))
                        Text(p.fa(), color = fg.copy(alpha = 0.5f), style = MaterialTheme.typography.labelMedium, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }, enabled = cur > 1) {
                Icon(Icons.Rounded.ChevronRight, null, tint = accent); Text("قبلی", color = accent) }
            if (marks.isNotEmpty()) Text("${marks.size.fa()} نشانک", color = fg.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.clickable { showJump = true }.padding(8.dp))
            TextButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, enabled = cur < count) {
                Text("بعدی", color = accent); Icon(Icons.Rounded.ChevronLeft, null, tint = accent) }
        }
    }

    if (showJump) {
        var v by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showJump = false },
            title = { Text("رفتن به صفحه") },
            text = {
                Column {
                    OutlinedTextField(v, { s -> v = s.filter { it.isDigit() } }, singleLine = true, label = { Text("شمارهٔ صفحه (۱ تا ${count.fa()})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp))
                    if (marks.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp)); SectionTitle("نشانک‌ها")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            marks.sorted().forEach { m -> SuggestionChip({ scope.launch { pager.scrollToPage(m - 1) }; showJump = false }, { Text("ص ${m.fa()}") }) }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ v.toIntOrNull()?.let { n -> scope.launch { pager.scrollToPage((n - 1).coerceIn(0, count - 1)) } }; showJump = false }) { Text("برو") } },
            dismissButton = { TextButton({ showJump = false }) { Text("انصراف") } })
    }
    if (showSettings) ModalBottomSheet(onDismissRequest = { showSettings = false }) {
        Column(Modifier.padding(24.dp, 0.dp, 24.dp, 32.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("اندازهٔ متن", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(vm.readerFont.toInt().fa(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(vm.readerFont, { vm.setReaderFontSize(it) }, valueRange = 14f..30f, steps = 7)
            Text("نمونهٔ متن با این اندازه", style = MaterialTheme.typography.bodyLarge.copy(fontSize = vm.readerFont.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("حالت کاغذی", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(sepia, { sepia = it; vm.store.sepia = it })
            }
        }
    }
}
