package ir.ketab.ai

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun filterHistory(list: List<QaEntry>, query: String, favOnly: Boolean): List<QaEntry> {
    val q = normFa(query)
    return list.filter { (!favOnly || it.fav) && (q.isEmpty() || normFa(it.question).contains(q) || normFa(it.answer).contains(q)) }.sortedByDescending { it.ts }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(vm: AppVM, onSource: (Source) -> Unit, onContinue: (QaEntry) -> Unit, onSnack: (String) -> Unit) {
    var favOnly by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = filterHistory(vm.history, query, favOnly)
    val groups = shown.groupBy { dayLabel(it.ts) }
    val c = MaterialTheme.colorScheme
    val favCount = vm.history.count { it.fav }

    Column(Modifier.fillMaxSize()) {
        Header("تاریخچه", "${vm.history.size.fa()} پرسش · ${favCount.fa()} نشان‌شده", Icons.Rounded.History)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            SegmentedButton(!favOnly, { favOnly = false }, SegmentedButtonDefaults.itemShape(0, 2), icon = {}) { Text("همه") }
            SegmentedButton(favOnly, { favOnly = true }, SegmentedButtonDefaults.itemShape(1, 2), icon = {}) {
                Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Star, null, Modifier.size(16.dp), tint = extras.gold); Spacer(Modifier.width(4.dp)); Text("نشان‌شده‌ها") }
            }
        }
        if (vm.history.isNotEmpty()) SearchField(query, { query = it }, "جستجو در پرسش‌ها و پاسخ‌ها", Modifier.padding(16.dp, 10.dp, 16.dp, 4.dp))
        when {
            vm.history.isEmpty() -> EmptyState(Icons.Rounded.History, "هنوز پرسشی نپرسیده‌اید", "هر پرسش و پاسخ اینجا ذخیره می‌شود تا بعداً دوباره بخوانید، نشان کنید یا به اشتراک بگذارید.", Modifier.padding(top = 24.dp))
            shown.isEmpty() && favOnly && query.isBlank() -> EmptyState(Icons.Rounded.StarBorder, "پاسخ نشان‌شده‌ای ندارید", "با لمس ستاره زیر هر پاسخ، آن را اینجا نگه دارید.", Modifier.padding(top = 24.dp))
            shown.isEmpty() -> EmptyState(Icons.Rounded.SearchOff, "موردی پیدا نشد", "عبارت دیگری را امتحان کنید.", Modifier.padding(top = 24.dp))
            else -> LazyColumn(contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                groups.forEach { (day, list) ->
                    stickyHeader(key = "d_$day") { Box(Modifier.fillMaxWidth().background(c.background.copy(alpha = 0.96f))) { SectionTitle(day, Modifier.padding(4.dp, 4.dp)) } }
                    items(list, key = { it.id }) { e ->
                        Box(Modifier.animateItem()) {
                            HistoryCard(vm, e, onSource, onContinue, onSnack)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(vm: AppVM, e: QaEntry, onSource: (Source) -> Unit, onContinue: (QaEntry) -> Unit, onSnack: (String) -> Unit) {
    var expanded by rememberSaveable(e.id) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    val clip = LocalClipboardManager.current
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().panel(20).clickable(onClickLabel = if (expanded) "بستن" else "نمایش کامل") { expanded = !expanded }
        .animateContentSize(spring(stiffness = 400f)).padding(14.dp, 12.dp, 6.dp, 6.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(e.question, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = c.onSurface, maxLines = if (expanded) 10 else 2, overflow = TextOverflow.Ellipsis)
                Text(buildString {
                    append(clock(e.ts))
                    if (e.sources.isNotEmpty()) append(" · ${e.sources.size.fa()} منبع")
                    e.book?.let { append(" · ").append(vm.title(it)) }
                }, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { vm.toggleFav(e.id) }) {
                Icon(if (e.fav) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (e.fav) "برداشتن نشان" else "نشان کردن", tint = if (e.fav) extras.gold else c.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(6.dp))
        if (!expanded) Text(plain(e.answer), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
        else {
            SelectionContainer { Text(md(e.answer, c.primary), style = MaterialTheme.typography.bodyLarge.copy(fontSize = vm.answerFont.sp, lineHeight = (vm.answerFont * 1.8f).sp), color = c.onSurface, modifier = Modifier.padding(end = 8.dp)) }
            if (e.sources.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { e.sources.forEach { s -> SourceChip(s) { onSource(s) } } }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ onContinue(e) }) { Icon(Icons.Rounded.Forum, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("ادامه در گفتگو") }
                Spacer(Modifier.weight(1f))
                val txt = shareText(e.question, e.answer, e.sources)
                IconButton({ clip.setText(AnnotatedString(txt)); onSnack("پاسخ با منابع کپی شد") }) { Icon(Icons.Rounded.ContentCopy, "کپی", tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
                IconButton({ shareIntent(ctx, txt) }) { Icon(Icons.Rounded.Share, "اشتراک", tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
                IconButton({ confirmDelete = true }) { Icon(Icons.Rounded.DeleteOutline, "حذف", tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
            }
        }
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, icon = { Icon(Icons.Rounded.DeleteOutline, null) },
        title = { Text("حذف این پرسش؟") }, text = { Text("این پرسش و پاسخ از تاریخچه حذف می‌شود.") },
        confirmButton = { TextButton({ confirmDelete = false; vm.deleteEntry(e.id) }) { Text("حذف", color = c.error) } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("انصراف") } })
}
