package com.wardrobe.mywardrobe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.wardrobe.mywardrobe.ui.theme.MyWardrobeTheme
import org.koin.android.ext.android.inject
import org.koin.androidx.compose.koinViewModel

class MainActivity : ComponentActivity() {

    private val settingsRepository: SettingsRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by settingsRepository.themeMode.collectAsState(initial = ThemeMode.SYSTEM)

            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            MyWardrobeTheme(darkTheme = darkTheme) {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val wardrobeViewModel: WardrobeViewModel = koinViewModel()
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val aiStylistViewModel: AiStylistViewModel = koinViewModel()
    val voiceViewModel: VoiceViewModel = koinViewModel()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    val tabs = listOf("Шкаф 👕", "Багаж 💼", "AI ✨", "Голос 🎙️")

    Scaffold(
        topBar = {
            if (showSettings) {
                TopAppBar(
                    title = { Text("Настройки") },
                    navigationIcon = {
                        TextButton(onClick = { showSettings = false }) { Text("← Назад") }
                    }
                )
            } else {
                TopAppBar(
                    title = { Text("Мой Гардероб") },
                    actions = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Настройки")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (showSettings) {
                SettingsScreen(viewModel = settingsViewModel)
            } else {
                TabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title, maxLines = 1) }
                        )
                    }
                }
                when (selectedTab) {
                    0 -> CatalogScreen(viewModel = wardrobeViewModel)
                    1 -> SuitcaseScreen(viewModel = wardrobeViewModel)
                    2 -> AiStylistScreen(viewModel = aiStylistViewModel)
                    3 -> VoiceScreen(
                        voiceViewModel = voiceViewModel,
                        wardrobeViewModel = wardrobeViewModel
                    )
                }
            }
        }
    }
}