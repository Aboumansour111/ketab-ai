package ir.ketab.ai

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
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

/* ───────────── فونت ───────────── */
val Vazir = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

/* ───────────── پالت: کاغذ گرم + جوهر عنابی + طلایی ───────────── */
val Gold = Color(0xFFC9A24E)
val GoldLight = Color(0xFFF1DDA8)
val GoldDeep = Color(0xFF9A7426)
val Danger = Color(0xFFC0473F)
val Success = Color(0xFF3E8E5E)
val GoldBrush = Brush.linearGradient(listOf(GoldLight, Gold, GoldDeep))

private val LightColors = lightColorScheme(
    primary = Color(0xFF7A2E3B), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF7DCDC), onPrimaryContainer = Color(0xFF3B0A14),
    secondary = Color(0xFF7A5A2E), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF3E1C2), onSecondaryContainer = Color(0xFF2B1A05),
    tertiary = Color(0xFF2F5D57), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDE7E1), onTertiaryContainer = Color(0xFF0A2420),
    error = Color(0xFFB3261E), onError = Color.White, errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFAF5EC), onBackground = Color(0xFF231B14),
    surface = Color(0xFFFAF5EC), onSurface = Color(0xFF231B14),
    surfaceVariant = Color(0xFFEFE5D5), onSurfaceVariant = Color(0xFF6B5D4F),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFDF9F2),
    surfaceContainer = Color(0xFFF6EFE3), surfaceContainerHigh = Color(0xFFF1E8DA), surfaceContainerHighest = Color(0xFFEBE1D1),
    outline = Color(0xFFB7A894), outlineVariant = Color(0xFFE2D6C4),
    inverseSurface = Color(0xFF392F26), inverseOnSurface = Color(0xFFFBEFE3), inversePrimary = Color(0xFFFFB2B9),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF0B6BC), onPrimary = Color(0xFF4F1622),
    primaryContainer = Color(0xFF6A2632), onPrimaryContainer = Color(0xFFFFDADD),
    secondary = Color(0xFFE5C48C), onSecondary = Color(0xFF3F2C07),
    secondaryContainer = Color(0xFF5A4318), onSecondaryContainer = Color(0xFFFBE2B6),
    tertiary = Color(0xFF9CD2C8), onTertiary = Color(0xFF02372F),
    tertiaryContainer = Color(0xFF1F4D46), onTertiaryContainer = Color(0xFFB8EEE4),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005), errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF16120E), onBackground = Color(0xFFEDE3D7),
    surface = Color(0xFF16120E), onSurface = Color(0xFFEDE3D7),
    surfaceVariant = Color(0xFF3A3128), onSurfaceVariant = Color(0xFFCDBFAE),
    surfaceContainerLowest = Color(0xFF110D0A), surfaceContainerLow = Color(0xFF1E1913),
    surfaceContainer = Color(0xFF231D17), surfaceContainerHigh = Color(0xFF2D261F), surfaceContainerHighest = Color(0xFF383029),
    outline = Color(0xFF968877), outlineVariant = Color(0xFF4A4036),
    inverseSurface = Color(0xFFEDE3D7), inverseOnSurface = Color(0xFF342C24), inversePrimary = Color(0xFF7A2E3B),
)

/** رنگ‌های تکمیلی که در colorScheme جا ندارند */
@Immutable
data class KetabExtras(val dark: Boolean, val gold: Color, val goldSoft: Color, val paper: Color, val ink: Color, val success: Color)

val LocalExtras = staticCompositionLocalOf { KetabExtras(false, Gold, GoldLight, Color(0xFFF7EEDC), Color(0xFF3B2F20), Success) }
val extras: KetabExtras @Composable get() = LocalExtras.current

/** حالت پوسته: ۰ = سیستم، ۱ = روشن، ۲ = تیره */
@Composable
fun isDark(mode: Int): Boolean = when (mode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }

@Composable
fun KetabTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val base = Typography()
    fun TextStyle.v() = copy(fontFamily = Vazir)
    val typo = Typography(
        displayLarge = base.displayLarge.v(), displayMedium = base.displayMedium.v(), displaySmall = base.displaySmall.v().copy(fontWeight = FontWeight.Bold),
        headlineLarge = base.headlineLarge.v().copy(fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.v().copy(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 36.sp),
        headlineSmall = base.headlineSmall.v().copy(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 32.sp),
        titleLarge = base.titleLarge.v().copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.v().copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp),
        titleSmall = base.titleSmall.v().copy(fontWeight = FontWeight.Medium),
        bodyLarge = base.bodyLarge.v().copy(lineHeight = 30.sp), bodyMedium = base.bodyMedium.v().copy(lineHeight = 24.sp),
        bodySmall = base.bodySmall.v().copy(lineHeight = 20.sp),
        labelLarge = base.labelLarge.v().copy(fontWeight = FontWeight.Medium), labelMedium = base.labelMedium.v(), labelSmall = base.labelSmall.v())
    val ex = if (dark) KetabExtras(true, Color(0xFFDDB66A), Color(0xFF4A3A1C), Color(0xFF1C1712), Color(0xFFE6DCCD), Color(0xFF8FD5A6))
             else KetabExtras(false, Color(0xFFA9802F), Color(0xFFF5E6C2), Color(0xFFF7EEDC), Color(0xFF3B2F20), Success)
    val shapes = Shapes(extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(32.dp))
    androidx.compose.runtime.CompositionLocalProvider(LocalExtras provides ex) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = typo, shapes = shapes, content = content)
    }
}

/** پس‌زمینهٔ صفحه: گرادیان ملایم کاغذی */
@Composable
fun backgroundBrush(): Brush {
    val c = MaterialTheme.colorScheme
    return Brush.verticalGradient(listOf(c.surfaceContainer, c.background, c.background))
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

private fun DrawScope.starTile(step: Float, col: Color) {
    val r = step * 0.30f
    val stroke = Stroke(width = 1.dp.toPx())
    var y = 0f; var row = 0
    while (y < size.height + step) {
        var x = if (row % 2 == 0) 0f else step / 2
        while (x < size.width + step) { drawPath(starPath(Offset(x, y), r), col, style = stroke); x += step }
        y += step * 0.75f; row++
    }
}

/** پس‌زمینهٔ نقش‌دار بسیار کم‌رنگ */
fun Modifier.starPattern(color: Color = Gold, step: Dp = 56.dp, alpha: Float = 0.05f) = drawBehind { starTile(step.toPx(), color.copy(alpha = alpha)) }

/** نشان ستاره‌ای پرشده با گرادیان طلایی */
@Composable
fun StarBadge(size: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val c = center; val r = this.size.minDimension / 2
            drawPath(starPath(c, r, 0.78f), GoldBrush)
            drawPath(starPath(c, r * 0.80f, 0.78f), Color(0x33201008), style = Stroke(1.5.dp.toPx()))
        }
        content()
    }
}

/** جداکنندهٔ تزئینی: خط ــ ستاره ــ خط */
@Composable
fun Ornament(modifier: Modifier = Modifier, color: Color = extras.gold) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, color.copy(alpha = 0.6f)))))
        Canvas(Modifier.padding(horizontal = 8.dp).size(10.dp)) { drawPath(starPath(center, size.minDimension / 2), color) }
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.6f), Color.Transparent))))
    }
}

/* ───────────── سطح‌ها ───────────── */

/** کارت گرد با حاشیهٔ نازک، سازگار با پوستهٔ روشن و تیره */
@Composable
fun Modifier.panel(radius: Int = 22, tone: Color = MaterialTheme.colorScheme.surfaceContainerLow): Modifier {
    val shape: Shape = RoundedCornerShape(radius.dp)
    return this.clip(shape).background(tone).border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
}

/** جلوهٔ shimmer برای اسکلت بارگذاری */
@Composable
fun Modifier.shimmer(radius: Int = 12): Modifier {
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-400f, 1200f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "x")
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val hi = MaterialTheme.colorScheme.surfaceContainerLow
    return this.clip(RoundedCornerShape(radius.dp)).background(Brush.linearGradient(listOf(base, hi, base), start = Offset(x, 0f), end = Offset(x + 400f, 200f)))
}

/** تبدیل markdown ساده (**پررنگ**، تیتر، فهرست) به متن قالب‌دار */
fun md(s: String, headColor: Color = Color.Unspecified) = buildAnnotatedString {
    val lines = s.trim().replace(Regex("\n{3,}"), "\n\n").lines()
    lines.forEachIndexed { i, raw ->
        var line = raw.trimEnd()
        val head = line.startsWith("#"); line = line.trimStart('#', ' ')
        if (line.startsWith("* ") || line.startsWith("- ")) line = "•  " + line.drop(2)
        val parts = line.split("**")
        parts.forEachIndexed { j, p ->
            if (j % 2 == 1 || head) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (head) headColor else Color.Unspecified)) { append(p) } else append(p)
        }
        if (i < lines.lastIndex) append("\n")
    }
}

/** متن ساده بدون نشانه‌های markdown، برای کپی و اشتراک */
fun plain(s: String) = md(s).text
