package ir.ketab.ai

import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AppVM = viewModel()
            val dark = isDark(vm.themeMode)
            // رنگ آیکن‌های نوار وضعیت را با پوستهٔ انتخابی هماهنگ کن
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            KetabTheme(dark) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Crossfade(vm.onboarded, label = "onboarding") { done ->
                        if (done) App(vm) else Onboarding { vm.finishOnboarding() }
                    }
                }
            }
        }
    }
}

private data class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)
private val tabs = listOf(
    Tab("پرسش", Icons.Outlined.AutoAwesome, Icons.Rounded.AutoAwesome),
    Tab("کتابخانه", Icons.Outlined.LibraryBooks, Icons.Rounded.LibraryBooks),
    Tab("جستجو", Icons.Outlined.Search, Icons.Rounded.Search),
    Tab("تاریخچه", Icons.Outlined.History, Icons.Rounded.History),
    Tab("تنظیمات", Icons.Outlined.Settings, Icons.Rounded.Settings),
)

@Composable
fun App(vm: AppVM = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var reader by remember { mutableStateOf<ReaderTarget?>(null) }
    var source by remember { mutableStateOf<Source?>(null) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val open: (ReaderTarget) -> Unit = { reader = it }
    val showSource: (Source) -> Unit = { source = it }
    val onSnack: (String) -> Unit = { msg -> scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(msg) } }
    val c = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize().background(backgroundBrush()).starPattern(extras.gold, alpha = if (extras.dark) 0.035f else 0.05f)) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snack) },
            topBar = { OfflineBanner(!vm.online) },
            bottomBar = {
                NavigationBar(containerColor = c.surfaceContainer, tonalElevation = 0.dp) {
                    tabs.forEachIndexed { i, t ->
                        val badge = i == 3 && vm.history.any { it.fav }
                        NavigationBarItem(selected = tab == i, onClick = { tab = i },
                            icon = {
                                BadgedBox(badge = { if (badge) Badge(containerColor = extras.gold) }) { Icon(if (tab == i) t.selectedIcon else t.icon, t.label) }
                            },
                            label = { Text(t.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }, alwaysShowLabel = true,
                            colors = NavigationBarItemDefaults.colors(indicatorColor = c.primaryContainer, selectedIconColor = c.onPrimaryContainer,
                                selectedTextColor = c.primary, unselectedIconColor = c.onSurfaceVariant, unselectedTextColor = c.onSurfaceVariant))
                    }
                }
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { pad ->
            Box(Modifier.padding(pad).consumeWindowInsets(pad)) {
                AnimatedContent(tab, label = "tab", transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { -dir * it / 12 }) togetherWith fadeOut(tween(150))
                }) {
                    when (it) {
                        0 -> AskScreen(vm, showSource, onSnack)
                        1 -> LibraryScreen(vm, open) { b -> vm.scope = b.id; tab = 0; onSnack("پرسش‌ها فقط از «${b.title}» پاسخ داده می‌شوند") }
                        2 -> SearchScreen(vm, open)
                        3 -> HistoryScreen(vm, showSource, { e -> vm.reopen(e); tab = 0 }, onSnack)
                        else -> SettingsScreen(vm, onSnack)
                    }
                }
            }
        }
        AnimatedVisibility(reader != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            reader?.let { r -> ReaderScreen(vm, r) { reader = null } }
        }
    }
    source?.let { s -> SourceSheet(vm, s, onOpen = { source = null; reader = ReaderTarget(s.book, s.page) }, onDismiss = { source = null }) }
    BackHandler(reader != null) { reader = null }
    BackHandler(reader == null && tab != 0) { tab = 0 }
}
