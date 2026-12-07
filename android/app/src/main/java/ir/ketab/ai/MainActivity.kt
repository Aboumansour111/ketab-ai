package ir.ketab.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.compose.viewModel

data class ReaderTarget(val book: String, val page: Int, val highlight: String? = null)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KetabTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { App() }
            }
        }
    }
}

private data class Tab(val label: String, val icon: ImageVector)
private val tabs = listOf(Tab("پرسش", Icons.Rounded.AutoAwesome), Tab("کتابخانه", Icons.Rounded.MenuBook), Tab("جستجو", Icons.Rounded.Search))

@Composable
fun App(vm: AppVM = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var reader by remember { mutableStateOf<ReaderTarget?>(null) }
    val open: (ReaderTarget) -> Unit = { reader = it }

    Box(Modifier.fillMaxSize().background(BgBrush).starPattern()) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar(containerColor = Color(0xF20A0F22), tonalElevation = 0.dp,
                    modifier = Modifier.drawBehind { drawLine(GoldLine, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx()) }) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(selected = tab == i, onClick = { tab = i },
                            icon = { Icon(t.icon, null) }, label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Ink, indicatorColor = Gold, selectedTextColor = Gold, unselectedIconColor = Muted, unselectedTextColor = Muted))
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad)) {
                Crossfade(tab, label = "tab") {
                    when (it) { 0 -> AskScreen(vm, open); 1 -> LibraryScreen(vm, open); else -> SearchScreen(vm, open) }
                }
            }
        }
        AnimatedVisibility(reader != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            reader?.let { r -> ReaderScreen(vm, r) { reader = null } }
        }
    }
    BackHandler(reader != null) { reader = null }
}
