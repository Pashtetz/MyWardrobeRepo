package com.wardrobe.mywardrobe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.wardrobe.mywardrobe.ui.theme.MyWardrobeTheme
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.compose.koinViewModel
import org.koin.core.context.startKoin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            startKoin {
                androidContext(this@MainActivity)
                modules(appModule)
            }
        } catch (e: Exception) {
            // Защита от повторной инициализации при повороте экрана
        }

        enableEdgeToEdge()
        setContent {
            MyWardrobeTheme {
                val viewModel: WardrobeViewModel = koinViewModel()
                var selectedTab by remember { mutableIntStateOf(0) }
                val tabs = listOf("Гардероб 👕", "Чемодан 💼")

                Scaffold { innerPadding ->
                    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        TabRow(selectedTabIndex = selectedTab) {
                            tabs.forEachIndexed { index, title ->
                                Tab(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    text = { Text(title) }
                                )
                            }
                        }

                        when (selectedTab) {
                            0 -> CatalogScreen(viewModel = viewModel)
                            1 -> SuitcaseScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}
