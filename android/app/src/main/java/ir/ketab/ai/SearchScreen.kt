package ir.ketab.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** پررنگ کردن کلمه‌های جستجو در متن */
fun highlight(text: String, q: String, fg: Color = Color(0xFF2A1A08), bg: Color = GoldLight): AnnotatedString {
    val words = q.split(' ', '\u200c').filter { it.length > 1 }
    return buildAnnotatedString {
        append(text)
        words.forEach { w -> var i = text.indexOf(w); while (i >= 0) { addStyle(SpanStyle(color = fg, background = bg, fontWeight = FontWeight.Bold), i, i + w.length); i = text.indexOf(w, i + w.length) } }
    }
}

@Composable
fun SearchScreen(vm: AppVM, open: (ReaderTarget) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Header("جستجو", "جستجوی کلمه در متن کتاب‌ها — رایگان و بدون سهمیه", Icons.Rounded.ManageSearch)
        SearchField(vm.searchQuery, { vm.searchQuery = it }, "مثلاً: عاشورا، تیمم، زکات", Modifier.padding(horizontal = 16.dp), onSearch = { vm.search() }) {
            if (vm.searching) CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp), strokeWidth = 2.dp)
            else IconButton(onClick = { vm.search() }, enabled = vm.searchQuery.isNotBlank()) { Icon(Icons.Rounded.ArrowCircleLeft, "جستجو", tint = c.primary) }
        }
        BookScope(vm)
        when {
            vm.searchError != null && vm.hits.isEmpty() -> {
                if (vm.searchError!!.startsWith("نتیجه")) EmptyState(Icons.Rounded.SearchOff, "نتیجه‌ای نیست", vm.searchError!!)
                else ErrorCard(vm.searchError!!, offline = true, modifier = Modifier.padding(16.dp)) { vm.search() }
            }
            vm.searching && vm.hits.isEmpty() -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(4) { Column(Modifier.fillMaxWidth().panel(18).padding(14.dp)) {
                    Box(Modifier.fillMaxWidth(0.5f).height(14.dp).shimmer(6)); Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(12.dp).shimmer(6)); Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth(0.8f).height(12.dp).shimmer(6)) } }
            }
            vm.hits.isEmpty() -> EmptyState(Icons.Rounded.Search, "در ${vm.books.sumOf { it.pages }.fa()} صفحه جستجو کن",
                "کلمه یا عبارت را بنویس؛ نتیجه‌ها با نام کتاب و شمارهٔ صفحه می‌آیند.", Modifier.padding(top = 32.dp))
            else -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("${vm.hits.size.fa()} نتیجه", color = c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium) }
                items(vm.hits, key = { "${it.book}_${it.page}_${it.score}" }) { h ->
                    Column(Modifier.animateItem().fillMaxWidth().panel(18).clickable(onClickLabel = "باز کردن صفحه") { open(ReaderTarget(h.book, h.page, vm.searchQuery)) }.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bookmark, null, tint = extras.gold, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                            Text(h.title, color = c.primary, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("ص ${h.page.fa()}", color = c.onSecondaryContainer, style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(c.secondaryContainer).padding(8.dp, 2.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(highlight(h.text, vm.searchQuery, c.onPrimaryContainer, c.primaryContainer), color = c.onSurface, style = MaterialTheme.typography.bodyMedium,
                            maxLines = 5, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookScope(vm: AppVM) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(16.dp, 8.dp, 16.dp, 0.dp)) {
        FilterChip(vm.searchBook != null, { open = true },
            { Text(vm.searchBook?.let { vm.title(it) } ?: "در همهٔ کتاب‌ها", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp)) },
            leadingIcon = { Icon(Icons.Rounded.FilterList, null, Modifier.size(18.dp)) },
            trailingIcon = { Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(18.dp)) })
        DropdownMenu(open, { open = false }, Modifier.heightIn(max = 420.dp)) {
            DropdownMenuItem({ Text("در همهٔ کتاب‌ها") }, { vm.searchBook = null; open = false; if (vm.searchQuery.isNotBlank()) vm.search() })
            HorizontalDivider()
            vm.books.forEach { b -> DropdownMenuItem({ Text(b.title, maxLines = 2) }, { vm.searchBook = b.id; open = false; if (vm.searchQuery.isNotBlank()) vm.search() }) }
        }
    }
}
