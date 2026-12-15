package ir.ketab.ai

import android.content.Context
import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val faDigitChars = "۰۱۲۳۴۵۶۷۸۹"
fun Int.fa() = toString().map { if (it.isDigit()) faDigitChars[it - '0'] else it }.joinToString("")
fun String.faDigits() = map { if (it in '0'..'9') faDigitChars[it - '0'] else it }.joinToString("")

/** ساعت پیام به شکل ۰۹:۰۵ */
fun clock(ts: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = ts }
    return String.format(java.util.Locale.US, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)).faDigits()
}

/** برچسب روز برای گروه‌بندی تاریخچه: امروز، دیروز، یا تاریخ میلادی با ارقام فارسی */
fun dayLabel(ts: Long, now: Long = System.currentTimeMillis()): String {
    fun key(t: Long) = java.util.Calendar.getInstance().apply { timeInMillis = t }.let { it.get(java.util.Calendar.YEAR) * 1000 + it.get(java.util.Calendar.DAY_OF_YEAR) }
    val d = key(now) - key(ts)
    return when (d) {
        0 -> "امروز"; 1 -> "دیروز"
        else -> java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US).format(java.util.Date(ts)).faDigits()
    }
}

fun shareIntent(ctx: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    runCatching { ctx.startActivity(Intent.createChooser(send, "اشتراک پاسخ").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** نوار بالای هر صفحه: نشان، عنوان، زیرعنوان و دکمه‌ها */
@Composable
fun Header(title: String, subtitle: String? = null, icon: ImageVector = Icons.Rounded.AutoStories, action: @Composable RowScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp, 12.dp, 10.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(c.primary), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.onPrimary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = c.onSurface, maxLines = 1)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        action()
    }
}

/** حالت خالی صفحه با نشان ستاره‌ای و توضیح */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val t = rememberInfiniteTransition(label = "empty")
    val float by t.animateFloat(-4f, 4f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "f")
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(110.dp).offset(y = float.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(110.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)))
            StarBadge(64.dp) { Icon(icon, null, tint = Color(0xFF2A1A08), modifier = Modifier.size(26.dp)) }
        }
        Spacer(Modifier.height(18.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        action?.let { Spacer(Modifier.height(16.dp)); it() }
    }
}

/** کارت خطا با دکمهٔ «تلاش دوباره» */
@Composable
fun ErrorCard(message: String, offline: Boolean, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.errorContainer).padding(14.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (offline) Icons.Rounded.CloudOff else Icons.Rounded.ErrorOutline, null, tint = c.onErrorContainer)
        Spacer(Modifier.width(10.dp))
        Text(message, color = c.onErrorContainer, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        onRetry?.let { FilledTonalButton(onClick = it, contentPadding = PaddingValues(14.dp, 6.dp)) {
            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("تلاش دوباره") } }
    }
}

/** نوار «آفلاین هستید» که با قطع اینترنت از بالا پایین می‌آید */
@Composable
fun OfflineBanner(visible: Boolean) {
    AnimatedVisibility(visible, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.inverseSurface).statusBarsPadding().padding(16.dp, 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(Icons.Rounded.WifiOff, null, tint = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("اتصال اینترنت برقرار نیست؛ کتاب‌های آفلاین در دسترس‌اند", color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** چیپ منبع: کتاب · صفحه */
@Composable
fun SourceChip(s: Source, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(c.secondaryContainer).border(1.dp, extras.gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
        .clickable(onClickLabel = "نمایش ${s.title} صفحه ${s.page}", onClick = onClick).padding(12.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Bookmark, null, tint = extras.gold, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
        Text(s.title, color = c.onSecondaryContainer, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 170.dp))
        Text(" · ص ${s.page.fa()}", color = c.onSecondaryContainer, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Canvas(Modifier.size(9.dp)) { drawPath(starPath(center, size.minDimension / 2), Gold) }
        Spacer(Modifier.width(8.dp))
        Text(text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

/** اسکلت بارگذاری یک ردیف کتاب */
@Composable
fun BookRowSkeleton() {
    Row(Modifier.fillMaxWidth().panel(22).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(62.dp, 88.dp).shimmer(8))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(0.8f).height(16.dp).shimmer(6))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(0.4f).height(12.dp).shimmer(6))
        }
    }
}
