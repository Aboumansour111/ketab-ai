package ir.ketab.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(vm: AppVM, onSnack: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    var confirm by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.refreshHealth(); vm.refreshQuota() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("تنظیمات", "ظاهر، متن و داده‌ها", Icons.Rounded.Settings)
        Column(Modifier.padding(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

            Group("ظاهر") {
                Text("پوسته", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                Spacer(Modifier.height(8.dp))
                val modes = listOf(Triple("سیستم", Icons.Rounded.BrightnessAuto, 0), Triple("روشن", Icons.Rounded.LightMode, 1), Triple("تیره", Icons.Rounded.DarkMode, 2))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { i, (label, icon, mode) ->
                        SegmentedButton(vm.themeMode == mode, { vm.setTheme(mode) }, SegmentedButtonDefaults.itemShape(i, modes.size),
                            icon = { Icon(icon, null, Modifier.size(18.dp)) }) { Text(label) }
                    }
                }
            }

            Group("اندازهٔ متن") {
                FontRow("متن پاسخ‌ها", vm.answerFont, 13f..24f) { vm.setAnswerFontSize(it) }
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surfaceContainerHigh).padding(12.dp)) {
                    Text("زکات بر نُه چیز واجب است (شرایع، ص ۱۴۲).", style = MaterialTheme.typography.bodyLarge.copy(fontSize = vm.answerFont.sp, lineHeight = (vm.answerFont * 1.8f).sp), color = c.onSurface)
                }
                Spacer(Modifier.height(12.dp))
                FontRow("متن کتاب‌خوان", vm.readerFont, 14f..30f) { vm.setReaderFontSize(it) }
            }

            Group("داده‌ها") {
                ActionRow(Icons.Rounded.AddComment, "شروع گفتگوی تازه", "پیام‌های صفحهٔ پرسش پاک می‌شود؛ تاریخچه می‌ماند", enabled = vm.messages.isNotEmpty()) {
                    vm.clearChat(); onSnack("گفتگوی تازه شروع شد")
                }
                ActionRow(Icons.Rounded.History, "پاک کردن تاریخچه", "${vm.history.count { !it.fav }.fa()} مورد؛ پاسخ‌های نشان‌شده حذف نمی‌شوند",
                    enabled = vm.history.any { !it.fav }, danger = true) { confirm = "history" }
                ActionRow(Icons.Rounded.StarBorder, "برداشتن همهٔ نشان‌ها", "${vm.history.count { it.fav }.fa()} پاسخ نشان‌شده",
                    enabled = vm.history.any { it.fav }, danger = true) { confirm = "favs" }
            }

            Group("درباره") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StarBadge(48.dp) { Icon(Icons.Rounded.AutoStories, null, tint = Color(0xFF2A1A08), modifier = Modifier.size(22.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("کتاب‌یار", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                        Text("نسخهٔ ${BuildConfig.VERSION_NAME.faDigits()} (${BuildConfig.VERSION_CODE.fa()})", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("کتاب‌یار به پرسش‌ها فقط از متن کتاب‌های کتابخانه پاسخ می‌دهد و برای هر مطلب، کتاب و شمارهٔ صفحه را می‌آورد. جستجوی کلمه رایگان است و سهمیه مصرف نمی‌کند.",
                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                val h = vm.health
                InfoRow(Icons.Rounded.Dns, "وضعیت سرور", when { h == null -> "در دسترس نیست"; h.ok -> "فعال"; else -> "مشکل دارد" },
                    if (h?.ok == true) extras.success else c.error)
                if (h != null && h.books > 0) InfoRow(Icons.Rounded.LibraryBooks, "کتاب‌ها روی سرور", "${h.books.fa()} کتاب", c.onSurfaceVariant)
                quotaLabel(vm.remaining)?.let { InfoRow(Icons.Rounded.Bolt, "سهمیه", "${(vm.remaining ?: 0).coerceAtLeast(0).fa()} پرسش امروز", c.onSurfaceVariant) }
                ActionRow(Icons.Rounded.WavingHand, "نمایش دوبارهٔ معرفی", null) { vm.replayOnboarding() }
            }
        }
    }

    confirm?.let { what ->
        AlertDialog(onDismissRequest = { confirm = null }, icon = { Icon(Icons.Rounded.DeleteOutline, null) },
            title = { Text(if (what == "history") "پاک کردن تاریخچه؟" else "برداشتن همهٔ نشان‌ها؟") },
            text = { Text(if (what == "history") "همهٔ پرسش‌ها و پاسخ‌های ذخیره‌شده جز نشان‌شده‌ها حذف می‌شوند. این کار برگشت‌پذیر نیست." else "پاسخ‌ها در تاریخچه می‌مانند ولی دیگر نشان‌شده نیستند.") },
            confirmButton = { TextButton({
                if (what == "history") { vm.clearHistory(); onSnack("تاریخچه پاک شد") } else { vm.clearFavorites(); onSnack("نشان‌ها برداشته شد") }
                confirm = null }) { Text("تأیید", color = c.error) } },
            dismissButton = { TextButton({ confirm = null }) { Text("انصراف") } })
    }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SectionTitle(title, Modifier.padding(start = 4.dp))
        Column(Modifier.fillMaxWidth().panel(22).padding(16.dp), content = content)
    }
}

@Composable
private fun FontRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.TextFields, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
        Text(value.toInt().fa(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    Slider(value, onChange, valueRange = range, steps = (range.endInclusive - range.start).toInt() - 1)
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String?, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val tint = when { !enabled -> c.onSurface.copy(alpha = 0.38f); danger -> c.error; else -> c.onSurface }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled, onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = tint)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f)) }
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String, valueColor: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
    }
}
