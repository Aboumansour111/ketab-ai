package ir.ketab.ai

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/* ───────────── توکن‌های طراحی ───────────── */
val Vazir = FontFamily(Font(R.font.vazirmatn_regular, FontWeight.Normal), Font(R.font.vazirmatn_bold, FontWeight.Bold))

val Gold = Color(0xFFDDB061)
val GoldLight = Color(0xFFF5DCA0)
val GoldDeep = Color(0xFFB0812F)
val Ink = Color(0xFF080C1A)
val Night = Color(0xFF111833)
val Card = Color(0xFF141C3A)
val CardHi = Color(0xFF1A2449)
val Glass = Color(0x14FFFFFF)
val Hairline = Color(0x1FFFFFFF)
val GoldLine = Color(0x40DDB061)
val Muted = Color(0xFF98A1BF)
val TextHi = Color(0xFFEFF1F8)
val Danger = Color(0xFFFF8A80)
val Success = Color(0xFF7BE0A0)

val BgBrush = Brush.verticalGradient(listOf(Color(0xFF16204A), Color(0xFF0C1226), Ink))
val GoldBrush = Brush.linearGradient(listOf(GoldLight, Gold, GoldDeep))

/** جلدهای کتاب: پالت‌های عمیق و آرام، با قاب طلایی */
private val coverPalettes = listOf(
    listOf(Color(0xFF6E2232), Color(0xFF2A0C16)), listOf(Color(0xFF17565A), Color(0xFF082125)),
    listOf(Color(0xFF34397F), Color(0xFF111334)), listOf(Color(0xFF7A5019), Color(0xFF2A1906)),
    listOf(Color(0xFF285F37), Color(0xFF0A2311)), listOf(Color(0xFF4B2A6B), Color(0xFF190C27)))
fun coverColors(id: String) = coverPalettes[(id.hashCode() and 0x7fffffff) % coverPalettes.size]
fun coverBrush(id: String): Brush = Brush.linearGradient(coverColors(id))

@Composable
fun KetabTheme(content: @Composable () -> Unit) {
    val base = Typography()
    fun TextStyle.v() = copy(fontFamily = Vazir)
    val typo = Typography(
        displaySmall = base.displaySmall.v(), headlineMedium = base.headlineMedium.v().copy(fontWeight = FontWeight.Bold, fontSize = 26.sp),
        headlineSmall = base.headlineSmall.v().copy(fontWeight = FontWeight.Bold, fontSize = 22.sp), titleLarge = base.titleLarge.v().copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.v().copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp), titleSmall = base.titleSmall.v(),
        bodyLarge = base.bodyLarge.v().copy(lineHeight = 30.sp), bodyMedium = base.bodyMedium.v().copy(lineHeight = 24.sp),
        bodySmall = base.bodySmall.v().copy(lineHeight = 20.sp), labelLarge = base.labelLarge.v(), labelMedium = base.labelMedium.v(), labelSmall = base.labelSmall.v())
    MaterialTheme(
        colorScheme = darkColorScheme(primary = Gold, onPrimary = Ink, secondary = GoldLight, background = Ink, surface = Night,
            onSurface = TextHi, onBackground = TextHi, surfaceVariant = CardHi, onSurfaceVariant = Muted, outline = Hairline,
            surfaceContainer = Night, surfaceContainerHigh = CardHi),
        typography = typo, content = content)
}

/* ───────────── نقش هندسی (ستاره هشت‌پر) ───────────── */

/** مسیر ستارهٔ هشت‌پر (خاتم) با مرکز c و شعاع بیرونی r */
fun starPath(c: Offset, r: Float, inner: Float = 0.62f): Path = Path().apply {
    for (i in 0 until 16) {
        val rr = if (i % 2 == 0) r else r * inner
        val a = Math.PI / 8 * i - Math.PI / 2
        val x = c.x + (rr * cos(a)).toFloat(); val y = c.y + (rr * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun DrawScope.starTile(step: Float, alpha: Float) {
    val r = step * 0.30f
    val col = Gold.copy(alpha = alpha)
    val stroke = Stroke(width = 1.dp.toPx())
    var y = 0f; var row = 0
    while (y < size.height + step) {
        var x = if (row % 2 == 0) 0f else step / 2
        while (x < size.width + step) {
            drawPath(starPath(Offset(x, y), r), col, style = stroke)
            x += step
        }
        y += step * 0.75f; row++
    }
}

/** پس‌زمینهٔ نقش‌دار بسیار کم‌رنگ */
fun Modifier.starPattern(step: Dp = 56.dp, alpha: Float = 0.045f) = drawBehind { starTile(step.toPx(), alpha) }

/** نشان ستاره‌ای پرشده با گرادیان طلایی */
@Composable
fun StarBadge(size: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val c = center; val r = this.size.minDimension / 2
            drawPath(starPath(c, r, 0.78f), GoldBrush)
            drawPath(starPath(c, r * 0.80f, 0.78f), Color(0x33080C1A), style = Stroke(1.5.dp.toPx()))
        }
        content()
    }
}

/** جداکنندهٔ تزئینی: خط ــ ستاره ــ خط */
@Composable
fun Ornament(modifier: Modifier = Modifier, color: Color = Gold) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, color.copy(alpha = 0.6f)))))
        Canvas(Modifier.padding(horizontal = 8.dp).size(10.dp)) { drawPath(starPath(center, size.minDimension / 2), color) }
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.6f), Color.Transparent))))
    }
}

/* ───────────── سطح‌ها ───────────── */
fun Modifier.glass(radius: Int = 22) = this.clip(RoundedCornerShape(radius.dp))
    .background(Brush.verticalGradient(listOf(CardHi.copy(alpha = 0.92f), Card.copy(alpha = 0.92f))))
    .border(1.dp, Hairline, RoundedCornerShape(radius.dp))

fun Modifier.goldOutline(radius: Int = 22) = this.clip(RoundedCornerShape(radius.dp))
    .background(Brush.verticalGradient(listOf(CardHi, Card)))
    .border(1.dp, Brush.linearGradient(listOf(GoldLine, Hairline, GoldLine)), RoundedCornerShape(radius.dp))

/** تبدیل markdown ساده (**پررنگ**، تیتر، فهرست) به متن قالب‌دار */
fun md(s: String) = buildAnnotatedString {
    val lines = s.trim().replace(Regex("\n{3,}"), "\n\n").lines()
    lines.forEachIndexed { i, raw ->
        var line = raw.trimEnd()
        val head = line.startsWith("#"); line = line.trimStart('#', ' ')
        if (line.startsWith("* ") || line.startsWith("- ")) line = "•  " + line.drop(2)
        val parts = line.split("**")
        parts.forEachIndexed { j, p ->
            if (j % 2 == 1 || head) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (head) GoldLight else Color.Unspecified)) { append(p) } else append(p)
        }
        if (i < lines.lastIndex) append("\n")
    }
}
