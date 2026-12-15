package ir.ketab.ai

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private data class Slide(val icon: ImageVector, val title: String, val body: String)

private val slides = listOf(
    Slide(Icons.Rounded.AutoStories, "به کتاب‌یار خوش آمدید", "پرسش‌هایتان را بپرسید؛ پاسخ فقط از متن کتاب‌ها ساخته می‌شود، نه از حدس و گمان."),
    Slide(Icons.Rounded.FormatQuote, "هر مطلب با کتاب و صفحه", "زیر هر پاسخ، منابع آمده است. با لمس هر منبع، متن همان صفحه را ببینید یا در کتاب‌خوان باز کنید."),
    Slide(Icons.Rounded.Star, "نگه دارید و به اشتراک بگذارید", "پاسخ‌ها در تاریخچه ذخیره می‌شوند. پاسخ‌های مهم را نشان کنید و همراه منابع کپی یا ارسال کنید."),
)

@Composable
fun Onboarding(onDone: () -> Unit) {
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    val t = rememberInfiniteTransition(label = "ob")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(50000, easing = LinearEasing)), label = "s")
    val glow by t.animateFloat(0.3f, 0.8f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "g")
    val last = pager.currentPage == slides.lastIndex

    Column(Modifier.fillMaxSize().background(backgroundBrush()).starPattern(extras.gold, alpha = 0.06f).systemBarsPadding().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!last) TextButton(onDone) { Text("رد شدن") } else Spacer(Modifier.height(48.dp))
        }
        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            val s = slides[i]
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(220.dp).clip(CircleShape).background(Brush.radialGradient(listOf(extras.gold.copy(alpha = glow * 0.4f), Color.Transparent))))
                    val line = extras.gold.copy(alpha = 0.5f)
                    androidx.compose.foundation.Canvas(Modifier.size(190.dp).rotate(spin)) {
                        drawPath(starPath(center, size.minDimension / 2, 0.80f), line, style = Stroke(1.4.dp.toPx()))
                        drawCircle(line, size.minDimension / 2 * 0.70f, style = Stroke(1.dp.toPx()))
                    }
                    StarBadge(110.dp) { Icon(s.icon, null, tint = Color(0xFF2A1A08), modifier = Modifier.size(44.dp)) }
                }
                Spacer(Modifier.height(32.dp))
                Text(s.title, style = MaterialTheme.typography.headlineMedium, color = c.onSurface, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(s.body, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
            repeat(slides.size) { i ->
                val sel = pager.currentPage == i
                val w by animateDpAsState(if (sel) 26.dp else 8.dp, label = "w")
                val col by animateColorAsState(if (sel) c.primary else c.outlineVariant, label = "c")
                Box(Modifier.padding(4.dp).height(8.dp).width(w).clip(CircleShape).background(col))
            }
        }
        Button(onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp)) {
            Text(if (last) "شروع کنیم" else "بعدی", style = MaterialTheme.typography.titleMedium)
        }
    }
}
