package ir.ketab.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** اسکرین‌شات طراحی روی JVM (گوشی ۳۶۰dp، راست‌به‌چپ). خروجی: app/build/outputs/roborazzi */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h760dp-xxhdpi", sdk = [34])
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            KetabTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(Modifier.fillMaxSize().background(BgBrush).starPattern()) { content() }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val books = listOf(
        Book("yawm-alhossain-1", "یوم الحسین، جلد اول", "دکتر علاء سالم", 412),
        Book("sharaye-1", "احکام نورانی اسلام (شرایع)، جلد ۱", "امام احمدالحسن ع", 318),
        Book("motashabehat-2", "متشابهات، جلد دوم", "امام احمدالحسن ع", 264),
        Book("aqaed-1", "عقاید اسلام", "امام احمدالحسن ع", 190),
    )

    @Test fun welcome() = shot("1-welcome") {
        Column {
            Header("کتاب‌یار", "پاسخ از متن کتاب‌ها، با شماره صفحه")
            Row(Modifier.padding(horizontal = 16.dp)) { QuotaPill(quotaLabel(18)!!, false) }
            Welcome {}
        }
    }

    @Test fun chat() = shot("2-chat") {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Header("کتاب‌یار", "پاسخ از متن کتاب‌ها، با شماره صفحه")
            Row(Modifier.padding(horizontal = 16.dp)) { QuotaPill(quotaLabel(17)!!, false) }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Bubble(Msg(true, "زکات به چه چیزهایی تعلق می‌گیرد؟", ts = 1733600000000)) {}
                Bubble(Msg(false, "**خلاصه:** زکات بر نُه چیز واجب است.\n\n- غلات چهارگانه: گندم، جو، خرما و کشمش\n- چهارپایان: شتر، گاو و گوسفند\n- طلا و نقره\n\nطبق این متن‌ها نتیجه می‌شود که بر سایر اموال زکات واجب نیست.",
                    listOf(Source("sharaye-1", "شرایع، جلد ۱", 142), Source("sharaye-1", "شرایع، جلد ۱", 143)), ts = 1733600060000)) {}
                Thinking()
            }
        }
    }

    @Test fun library() = shot("3-library") {
        Column(Modifier.padding(bottom = 16.dp)) {
            Header("کتابخانه", "۶۷ کتاب · ۱۴٬۲۰۰ صفحه")
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                books.forEach { b ->
                    Row(Modifier.fillMaxWidth().glass(22).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        BookCover(b, Modifier.size(66.dp, 92.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.title, color = TextHi, style = MaterialTheme.typography.titleMedium)
                            Text("${b.pages.fa()} صفحه", color = Muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    @Test fun quotaFinished() = shot("4-quota-empty") {
        Column { Header("کتاب‌یار"); Row(Modifier.padding(16.dp)) { QuotaPill(quotaLabel(0)!!, true) }; Ornament(Modifier.padding(32.dp)) }
    }
}
