package com.wardrobe.mywardrobe

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

data class UiItem(val name: String, val status: String, val lookName: String, val season: String)

@Composable
fun CatalogScreenCleanUI() {
    var searchText by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<String?>(null) }

    var isWinterExpanded by remember { mutableStateOf(false) }
    var isSpringExpanded by remember { mutableStateOf(false) }
    var isSummerExpanded by remember { mutableStateOf(false) }
    var isAutumnExpanded by remember { mutableStateOf(false) }

    val statuses = listOf("В шкафу", "В поездке", "В стирке")

    val allItems = remember {
        listOf(
            UiItem("Зимняя куртка", "В шкафу", "Горнолыжный", "Зима"),
            UiItem("Термобелье", "В стирке", "Горнолыжный", "Зима"),
            UiItem("Шерстяной свитер", "В шкафу", "Морозный офис", "Зима"),
            UiItem("Теплые брюки", "В шкафу", "Морозный офис", "Зима"),

            UiItem("Ветровка", "В шкафу", "Майские праздники", "Весна"),
            UiItem("Кроссовки", "В поездке", "Майские праздники", "Весна"),
            UiItem("Плащ-дождевик", "В шкафу", "Дождливый день", "Весна"),
            UiItem("Резиновые сапоги", "В шкафу", "Дождливый день", "Весна"),

            UiItem("Шорты карго", "В шкафу", "На пляж", "Лето"),
            UiItem("Шлепанцы", "В поездке", "На пляж", "Лето"),
            UiItem("Легкая футболка", "В стирке", "Вечернее кино", "Лето"),
            UiItem("Джинсовка", "В шкафу", "Вечернее кино", "Лето"),

            UiItem("Осеннее пальто", "В шкафу", "Городской кэжуал", "Осень"),
            UiItem("Ботинки кожаные", "В шкафу", "Городской кэжуал", "Осень"),
            UiItem("Пиджак серый", "В шкафу", "Учеба / Работа", "Осень"),
            UiItem("Классические брюки", "В шкафу", "Учеба / Работа", "Осень")
        )
    }

    val filteredItems = remember(searchText, selectedStatusFilter) {
        allItems.filter { item ->
            val matchesSearch = searchText.isEmpty() || item.name.contains(searchText, ignoreCase = true)
            val matchesStatus = selectedStatusFilter == null || item.status == selectedStatusFilter
            matchesSearch && matchesStatus
        }
    }

    val isSearching = searchText.isNotEmpty() || selectedStatusFilter != null

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                label = { Text("Поиск вещей...") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                statuses.forEach { status ->
                    val isSelected = selectedStatusFilter == status
                    val containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

                    Box(
                        modifier = Modifier
                            .background(containerColor, RoundedCornerShape(8.dp))
                            .clickable { selectedStatusFilter = if (isSelected) null else status }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(text = status, color = contentColor, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                val seasons = listOf("Зима", "Весна", "Лето", "Осень")

                seasons.forEach { seasonTitle ->
                    val seasonItems = filteredItems.filter { it.season == seasonTitle }

                    if (seasonItems.isNotEmpty()) {
                        item {
                            val isExpanded = when (seasonTitle) {
                                "Зима" -> isWinterExpanded || isSearching
                                "Весна" -> isSpringExpanded || isSearching
                                "Лето" -> isSummerExpanded || isSearching
                                else -> isAutumnExpanded || isSearching
                            }

                            // Кастомные цвета шрифтов для заголовков пор года
                            val seasonColor = when (seasonTitle) {
                                "Зима" -> Color(0xFF2196F3)  // Синий
                                "Весна" -> Color(0xFF4CAF50)  // Зеленый
                                "Лето" -> Color(0xFFFF9800)   // Оранжевый
                                else -> Color(0xFF8D6E63)     // Коричневый (Осень)
                            }

                            SeasonCard(
                                title = seasonTitle,
                                titleColor = seasonColor,
                                isExpanded = isExpanded,
                                onCardClick = {
                                    if (!isSearching) {
                                        when (seasonTitle) {
                                            "Зима" -> isWinterExpanded = !isWinterExpanded
                                            "Весна" -> isSpringExpanded = !isSpringExpanded
                                            "Лето" -> isSummerExpanded = !isSummerExpanded
                                            "Осень" -> isAutumnExpanded = !isAutumnExpanded
                                        }
                                    }
                                }
                            ) {
                                Column(modifier = Modifier.padding(start = 8.dp, top = 8.dp)) {
                                    val looksInSeason = seasonItems.groupBy { it.lookName }

                                    looksInSeason.forEach { (lookName, itemsInLook) ->
                                        Text(
                                            text = "Образ: $lookName",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                                        )

                                        itemsInLook.forEach { item ->
                                            SimpleItemRow(name = item.name, status = item.status)
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SeasonCard(
    title: String,
    titleColor: Color,
    isExpanded: Boolean,
    onCardClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCardClick() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor // Применяем кастомный цвет шрифта
                )
                Text(text = if (isExpanded) "▲" else "▼")
            }

            AnimatedVisibility(visible = isExpanded) {
                content()
            }
        }
    }
}

@Composable
fun SimpleItemRow(name: String, status: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = name, style = MaterialTheme.typography.bodyLarge)

        val (bg, text) = when (status) {
            "В шкафу" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
            "В поездке" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        }

        Box(
            modifier = Modifier
                .background(bg, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(text = status, color = text, style = MaterialTheme.typography.labelSmall)
        }
    }
}
@Preview(showBackground = true, showSystemUi = true)
@Composable
fun CatalogScreenPreview() {
    MaterialTheme {
        CatalogScreenCleanUI()
    }
}