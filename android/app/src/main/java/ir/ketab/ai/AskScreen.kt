package ir.ketab.ai

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

val suggestions = listOf(
    "چرا امام حسین به عراق رفت؟",
    "احکام تیمم چیست؟",
    "زکات به چه چیزهایی تعلق می‌گیرد؟",
    "نقش حضرت زینب در کربلا چه بود؟",
    "بچه ۱۴ ساله باید نماز بخواند؟",
)

@Composable
fun AskScreen(vm: AppVM, onSource: (Source) -> Unit, onSnack: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var lastSize by remember { mutableIntStateOf(vm.messages.size) }
    LaunchedEffect(vm.messages.size, vm.thinking) {
        if (vm.messages.isNotEmpty() && (vm.messages.size > lastSize || vm.thinking)) list.animateScrollToItem(vm.messages.size)
        lastSize = vm.messages.size
    }
    LaunchedEffect(Unit) { vm.refreshQuota() }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(vm.messages.size) { editing?.let { if (it >= vm.messages.size || !vm.messages[it].user) { editing = null; input = "" } } }
    val atBottom by remember { derivedStateOf { val info = list.layoutInfo; val last = info.visibleItemsInfo.lastOrNull(); last == null || last.index >= info.totalItemsCount - 1 } }
    val send = {
        if (input.isNotBlank() && !vm.thinking) {
            val e = editing
            if (e != null) vm.editAt(e, input) else vm.ask(input)
            input = ""; editing = null
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Header("کتاب‌یار", "پاسخ فقط از متن کتاب‌ها، با شماره صفحه") {
            AnimatedVisibility(vm.messages.isNotEmpty(), enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                IconButton(onClick = { vm.clearChat(); onSnack("گفتگوی تازه شروع شد؛ پاسخ‌ها در تاریخچه می‌مانند") }) {
                    Icon(Icons.Rounded.AddComment, "گفتگوی تازه", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            ScopePicker(vm)
            Spacer(Modifier.width(8.dp))
            quotaLabel(vm.remaining)?.let { QuotaPill(it, (vm.remaining ?: 1) <= 0) }
        }
        Box(Modifier.weight(1f)) {
            if (vm.messages.isEmpty()) Welcome(vm.books.size) { vm.ask(it) }
            else LazyColumn(state = list, contentPadding = PaddingValues(16.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                itemsIndexed(vm.messages, key = { i, m -> "${m.ts}_${m.user}_$i" }) { i, m ->
                    Appear(System.currentTimeMillis() - m.ts < 5000) {
                        Bubble(m, fav = vm.isFav(m.id), fontSize = vm.answerFont, question = if (m.user) null else vm.questionFor(m),
                            onSource = onSource, onFav = { vm.toggleFav(m.id); onSnack(if (vm.isFav(m.id)) "به نشان‌شده‌ها اضافه شد" else "از نشان‌شده‌ها برداشته شد") },
                            onRetry = { vm.retry(m) }, onCopied = { onSnack(if (m.user) "پرسش کپی شد" else "پاسخ با منابع کپی شد") },
                            onDelete = if (vm.thinking) null else ({ confirmDelete = i }),
                            onEdit = if (m.user && !vm.thinking) ({ editing = i; input = m.text }) else null)
                    }
                }
                item(key = "typing") { if (vm.thinking) Appear { Thinking() } else Spacer(Modifier.height(4.dp)) }
            }
            androidx.compose.animation.AnimatedVisibility(vm.messages.isNotEmpty() && !atBottom, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)) {
                SmallFloatingActionButton(onClick = { scope.launch { list.animateScrollToItem(vm.messages.size) } },
                    containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shape = CircleShape) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "رفتن به پایین")
                }
            }
        }
        confirmDelete?.let { i ->
            AlertDialog(onDismissRequest = { confirmDelete = null },
                icon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                title = { Text("حذف پیام") },
                text = { Text(if (vm.messages.getOrNull(i)?.user == true) "این پرسش و پاسخش حذف شود؟" else "این پاسخ حذف شود؟") },
                confirmButton = { TextButton(onClick = { vm.deleteAt(i); if (editing != null) { editing = null; input = "" }; confirmDelete = null }) { Text("حذف", color = MaterialTheme.colorScheme.error) } },
                dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("انصراف") } })
        }
        AnimatedVisibility(editing != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            val c = MaterialTheme.colorScheme
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.secondaryContainer)
                .padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Edit, null, tint = c.onSecondaryContainer, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(8.dp))
                Text("ویرایش پرسش — با ارسال، پاسخ تازه گرفته می‌شود", color = c.onSecondaryContainer, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { editing = null; input = "" }) { Text("لغو") }
            }
        }
        InputBar(input, { input = it }, enabled = !vm.thinking, onSend = send)
    }
}

/** ورود نرم هر پیام تازه: محو + لغزش از پایین (پیام‌های قدیمی بی‌انیمیشن) */
@Composable
fun Appear(animate: Boolean = true, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(!animate).apply { targetState = true } }
    AnimatedVisibility(state, enter = fadeIn(tween(280)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 4 }) { content() }
}

@Composable
private fun InputBar(value: String, onChange: (String) -> Unit, enabled: Boolean, onSend: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(color = c.surfaceContainerLow, tonalElevation = 2.dp, shadowElevation = 6.dp, shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth().padding(12.dp, 8.dp)) {
        Row(Modifier.padding(start = 6.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(value, onChange, Modifier.weight(1f), placeholder = { Text("سؤالت را دربارهٔ کتاب‌ها بپرس…", color = c.onSurfaceVariant) },
                maxLines = 5, textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 26.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { onSend() }),
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
            val active = value.isNotBlank() && enabled
            val bg by animateColorAsState(if (active) c.primary else c.surfaceContainerHighest, label = "send")
            val scale by animateFloatAsState(if (active) 1f else 0.9f, spring(dampingRatio = 0.5f), label = "sc")
            Box(Modifier.size(48.dp).graphicsScale(scale).clip(CircleShape).background(bg)
                .clickable(active, onClickLabel = "ارسال پرسش") { onSend() }, contentAlignment = Alignment.Center) {
                if (!enabled) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = c.primary)
                else Icon(Icons.AutoMirrored.Rounded.Send, "ارسال", tint = if (active) c.onPrimary else c.onSurfaceVariant)
            }
        }
    }
}

internal fun Modifier.graphicsScale(s: Float) = this.graphicsLayer { scaleX = s; scaleY = s }

@Composable
private fun ScopePicker(vm: AppVM) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(selected = vm.scope != null, onClick = { open = true },
            label = { Text(vm.scope?.let { vm.title(it) } ?: "همه کتاب‌ها", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 170.dp)) },
            leadingIcon = { Icon(Icons.Rounded.FilterList, "محدودهٔ پرسش", Modifier.size(18.dp)) },
            trailingIcon = { Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(18.dp)) },
            shape = RoundedCornerShape(14.dp))
        DropdownMenu(open, { open = false }, modifier = Modifier.heightIn(max = 420.dp)) {
            DropdownMenuItem({ Text("همه کتاب‌ها") }, { vm.scope = null; open = false }, leadingIcon = { Icon(Icons.Rounded.LibraryBooks, null) })
            HorizontalDivider()
            vm.books.forEach { b -> DropdownMenuItem({ Text(b.title, maxLines = 2) }, { vm.scope = b.id; open = false },
                leadingIcon = { if (vm.scope == b.id) Icon(Icons.Rounded.Check, null) }) }
        }
    }
}

@Composable
internal fun QuotaPill(text: String, empty: Boolean) {
    val c = MaterialTheme.colorScheme
    val bg = if (empty) c.errorContainer else c.tertiaryContainer
    val fg = if (empty) c.onErrorContainer else c.onTertiaryContainer
    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(10.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Bolt, null, tint = fg, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
internal fun Welcome(bookCount: Int, onPick: (String) -> Unit) {
    val t = rememberInfiniteTransition(label = "g")
    val glow by t.animateFloat(0.35f, 0.85f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "a")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(60000, easing = LinearEasing)), label = "s")
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp, 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(12.dp))
        Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(160.dp).clip(CircleShape).background(Brush.radialGradient(listOf(extras.gold.copy(alpha = glow * 0.35f), Color.Transparent))))
            val line = extras.gold.copy(alpha = 0.45f)
            Canvas(Modifier.size(140.dp).rotate(spin)) {
                drawPath(starPath(center, size.minDimension / 2, 0.80f), line, style = Stroke(1.2.dp.toPx()))
                drawCircle(line, size.minDimension / 2 * 0.70f, style = Stroke(1.dp.toPx()))
            }
            StarBadge(88.dp) { Icon(Icons.Rounded.AutoStories, null, tint = Color(0xFF2A1A08), modifier = Modifier.size(36.dp)) }
        }
        Spacer(Modifier.height(12.dp))
        Text("از کتاب‌ها بپرس", style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
        Text("پاسخ‌ها فقط از متن کتاب‌های کتابخانه ساخته می‌شوند؛ با استدلال و ارجاع به کتاب و صفحه.",
            style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        if (bookCount > 0) Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoPill(Icons.Rounded.LibraryBooks, "${bookCount.fa()} کتاب")
            InfoPill(Icons.Rounded.FormatQuote, "ارجاع به صفحه")
        }
        Ornament(Modifier.fillMaxWidth(0.6f).padding(vertical = 20.dp))
        SectionTitle("پرسش‌های پیشنهادی", Modifier.fillMaxWidth())
        suggestions.forEachIndexed { i, s ->
            val st = remember { MutableTransitionState(false).apply { targetState = true } }
            AnimatedVisibility(st, enter = fadeIn(tween(300, delayMillis = 80 * i)) + slideInHorizontally(tween(350, delayMillis = 80 * i)) { -it / 6 }) {
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).panel(18).clickable(onClickLabel = "پرسیدن") { onPick(s) }.padding(14.dp, 13.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(c.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = c.onPrimaryContainer, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(s, color = c.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronLeft, null, tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun InfoPill(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.clip(RoundedCornerShape(50)).background(c.surfaceContainerHigh).padding(12.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(15.dp), tint = c.primary); Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Bubble(
    m: Msg,
    fav: Boolean = false,
    fontSize: Float = 16f,
    question: String? = null,
    onSource: (Source) -> Unit = {},
    onFav: () -> Unit = {},
    onRetry: () -> Unit = {},
    onCopied: () -> Unit = {},
    onDelete: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val clip = LocalClipboardManager.current
    val ctx = LocalContext.current
    if (m.user) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        var menu by remember { mutableStateOf(false) }
        Box {
            Column(Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)).background(c.primary)
                .combinedClickable(onClick = { menu = true }, onLongClick = { menu = true }, onClickLabel = "گزینه‌های پیام").padding(16.dp, 11.dp)) {
                Text(m.text, color = c.onPrimary, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, fontSize = (fontSize - 1).sp, lineHeight = (fontSize * 1.6f).sp))
                if (m.ts > 0) Text(clock(m.ts), color = c.onPrimary.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End))
            }
            DropdownMenu(menu, { menu = false }) {
                if (onEdit != null) DropdownMenuItem(text = { Text("ویرایش") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Text("کپی") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { menu = false; clip.setText(AnnotatedString(m.text)); onCopied() })
                if (onDelete != null) DropdownMenuItem(text = { Text("حذف", color = c.error) }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = c.error) }, onClick = { menu = false; onDelete() })
            }
        }
    } else if (m.error) {
        Column(Modifier.fillMaxWidth()) {
            ErrorCard(m.text, m.offline, onRetry = if (m.retry != null) onRetry else null)
        }
    } else Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp, 24.dp, 24.dp, 24.dp)).background(c.surfaceContainerLowest)
        .border(1.dp, c.outlineVariant, RoundedCornerShape(6.dp, 24.dp, 24.dp, 24.dp)).padding(16.dp, 14.dp, 16.dp, 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StarBadge(22.dp) { Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF2A1A08), modifier = Modifier.size(11.dp)) }
            Spacer(Modifier.width(8.dp))
            Text("پاسخ از کتاب‌ها", color = c.primary, style = MaterialTheme.typography.labelLarge)
            if (m.ts > 0) Text("  ·  ${clock(m.ts)}", color = c.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            if (m.cached) Text("  ·  ذخیره‌شده", color = c.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(8.dp))
        SelectionContainer {
            Text(md(m.text, c.primary), color = c.onSurface, style = MaterialTheme.typography.bodyLarge.copy(fontSize = fontSize.sp, lineHeight = (fontSize * 1.8f).sp))
        }
        if (m.sources.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Ornament(Modifier.fillMaxWidth().padding(bottom = 8.dp), color = c.outline)
            Text("منابع — برای دیدن متن صفحه لمس کنید", color = c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                m.sources.forEach { s -> SourceChip(s) { onSource(s) } }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            val txt = shareText(question, m.text, m.sources)
            IconButton(onClick = { clip.setText(AnnotatedString(txt)); onCopied() }) { Icon(Icons.Rounded.ContentCopy, "کپی پاسخ با منابع", tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
            IconButton(onClick = { shareIntent(ctx, txt) }) { Icon(Icons.Rounded.Share, "اشتراک پاسخ", tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
            if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, "حذف", tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
            if (m.id != 0L) {
                val sc by animateFloatAsState(if (fav) 1.15f else 1f, spring(dampingRatio = 0.35f), label = "fav")
                IconButton(onClick = onFav) {
                    Icon(if (fav) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (fav) "برداشتن نشان" else "نشان کردن پاسخ",
                        tint = if (fav) extras.gold else c.onSurfaceVariant, modifier = Modifier.size(22.dp).graphicsScale(sc))
                }
            }
        }
    }
}

/** نشانگر «در حال نوشتن»: سه نقطهٔ موجی + خطوط shimmer */
@Composable
internal fun Thinking() {
    val t = rememberInfiniteTransition(label = "t")
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp, 24.dp, 24.dp, 24.dp)).background(c.surfaceContainerLowest)
        .border(1.dp, c.outlineVariant, RoundedCornerShape(6.dp, 24.dp, 24.dp, 24.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { i ->
                val y by t.animateFloat(0f, -5f, infiniteRepeatable(tween(420, delayMillis = i * 140, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "d$i")
                Box(Modifier.padding(3.dp).offset(y = y.dp).size(8.dp).clip(CircleShape).background(c.primary))
            }
            Spacer(Modifier.width(10.dp)); Text("در حال جستجو در کتاب‌ها و نوشتن پاسخ…", color = c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(12.dp).shimmer(6)); Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(0.85f).height(12.dp).shimmer(6)); Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(0.6f).height(12.dp).shimmer(6))
    }
}
