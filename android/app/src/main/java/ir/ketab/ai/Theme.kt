package ir.ketab.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Vazir = FontFamily(Font(R.font.vazirmatn_regular, FontWeight.Normal), Font(R.font.vazirmatn_bold, FontWeight.Bold))
val Gold = Color(0xFFE8B45A)
val GoldLight = Color(0xFFF6D48F)
val Ink = Color(0xFF0B1020)
val Night = Color(0xFF131A33)
val Glass = Color(0x1AFFFFFF)
val Muted = Color(0xFF9AA3C0)

val BgBrush = Brush.verticalGradient(listOf(Color(0xFF18214A), Ink, Color(0xFF070A15)))
val GoldBrush = Brush.linearGradient(listOf(GoldLight, Gold, Color(0xFFC98E2E)))

fun coverBrush(id: String): Brush {
    val pal = listOf(
        listOf(Color(0xFF7B2C3B), Color(0xFF2A0E1A)), listOf(Color(0xFF1E5A5A), Color(0xFF0A2328)),
        listOf(Color(0xFF3B3F8F), Color(0xFF14163A)), listOf(Color(0xFF8A5A1E), Color(0xFF2E1D08)),
        listOf(Color(0xFF2E6B3A), Color(0xFF0C2612)))
    val c = pal[(id.hashCode() and 0x7fffffff) % pal.size]
    return Brush.linearGradient(c)
}

@Composable
fun KetabTheme(content: @Composable () -> Unit) {
    val base = Typography()
    fun TextStyle.v() = copy(fontFamily = Vazir)
    val typo = Typography(
        displaySmall = base.displaySmall.v(), headlineMedium = base.headlineMedium.v().copy(fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.v().copy(fontWeight = FontWeight.Bold), titleLarge = base.titleLarge.v().copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.v().copy(fontWeight = FontWeight.Bold), titleSmall = base.titleSmall.v(),
        bodyLarge = base.bodyLarge.v().copy(lineHeight = 30.sp), bodyMedium = base.bodyMedium.v().copy(lineHeight = 24.sp),
        bodySmall = base.bodySmall.v(), labelLarge = base.labelLarge.v(), labelMedium = base.labelMedium.v(), labelSmall = base.labelSmall.v())
    MaterialTheme(
        colorScheme = darkColorScheme(primary = Gold, onPrimary = Ink, secondary = GoldLight, background = Ink, surface = Night,
            onSurface = Color(0xFFEDEFF7), onBackground = Color(0xFFEDEFF7), surfaceVariant = Color(0xFF1C2445), onSurfaceVariant = Muted, outline = Color(0x33FFFFFF)),
        typography = typo, content = content)
}

fun Modifier.glass(radius: Int = 22) = this.clip(RoundedCornerShape(radius.dp)).background(Glass)
    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(radius.dp))

/** تبدیل markdown ساده (**پررنگ**، تیتر، فهرست) به متن قالب‌دار */
fun md(s: String) = buildAnnotatedString {
    s.lines().forEachIndexed { i, raw ->
        var line = raw.trimEnd()
        val head = line.startsWith("#"); line = line.trimStart('#', ' ')
        if (line.startsWith("* ") || line.startsWith("- ")) line = "•  " + line.drop(2)
        val parts = line.split("**")
        parts.forEachIndexed { j, p ->
            if (j % 2 == 1 || head) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (head) GoldLight else Color.Unspecified)) { append(p) } else append(p)
        }
        if (i < s.lines().lastIndex) append("\n")
    }
}
