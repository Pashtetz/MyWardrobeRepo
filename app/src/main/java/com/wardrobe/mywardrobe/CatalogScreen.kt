package com.wardrobe.mywardrobe

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
fun CatalogScreen(viewModel: WardrobeViewModel) {
    val searchText by viewModel.searchText.collectAsState()
    val selectedStatusFilter by viewModel.selectedStatusFilter.collectAsState()
    val allItems by viewModel.wardrobeItems.collectAsState()

    var isWinterExpanded by remember { mutableStateOf(false) }
    var isSpringExpanded by remember { mutableStateOf(false) }
    var isSummerExpanded by remember { mutableStateOf(false) }
    var isAutumnExpanded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val statuses = listOf("В шкафу", "В поездке", "В стирке")

    val filteredItems = remember(searchText, selectedStatusFilter, allItems) {
        allItems.filter { item ->
            val matchesSearch = searchText.isEmpty() || item.name.contains(searchText, ignoreCase = true)
            val matchesStatus = selectedStatusFilter == null || item.status == selectedStatusFilter
            matchesSearch && matchesStatus
        }
    }

    val isSearching = searchText.isNotEmpty() || selectedStatusFilter != null

    if (showAddDialog) {
        AddItemDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, season, weight, tags, look ->
                viewModel.addLocalItem(name, season, weight, tags, look)
                showAddDialog = false
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        SyncBanner(viewModel)
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = searchText,
            onValueChange = { viewModel.updateSearchText(it) },
            label = { Text("Поиск вещей...") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                statuses.forEach { status ->
                    val isSelected = selectedStatusFilter == status
                    val containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    Box(
                        modifier = Modifier
                            .background(containerColor, RoundedCornerShape(8.dp))
                            .clickable { viewModel.toggleStatusFilter(status) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(text = status, color = contentColor, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Своя вещь", tint = MaterialTheme.colorScheme.primary)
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
                    item(key = seasonTitle) {
                        val isExpanded = when (seasonTitle) {
                            "Зима" -> isWinterExpanded || isSearching
                            "Весна" -> isSpringExpanded || isSearching
                            "Лето" -> isSummerExpanded || isSearching
                            else -> isAutumnExpanded || isSearching
                        }
                        val seasonColor = when (seasonTitle) {
                            "Зима" -> Color(0xFF2196F3)
                            "Весна" -> Color(0xFF4CAF50)
                            "Лето" -> Color(0xFFFF9800)
                            else -> Color(0xFF8D6E63)
                        }
                        SeasonCard(
                            title = "$seasonTitle · ${seasonItems.size}",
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
                                        InteractiveItemRow(
                                            item = item,
                                            onPackClick = { viewModel.addItemToSuitcase(item) },
                                            onWashClick = { viewModel.toggleWashingStatus(item) },
                                            onDeleteClick = if (item.isLocal) {
                                                { viewModel.deleteLocalItem(item) }
                                            } else null
                                        )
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
                modifier = Modifier.fillMaxWidth().clickable { onCardClick() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = titleColor)
                Text(text = if (isExpanded) "▲" else "▼")
            }
            AnimatedVisibility(visible = isExpanded) { content() }
        }
    }
}

@Composable
fun InteractiveItemRow(
    item: UiItem,
    onPackClick: () -> Unit,
    onWashClick: () -> Unit,
    onDeleteClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = if (item.isLocal) "${item.weightGrams} г · своя" else "${item.weightGrams} г",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(onClick = onWashClick) {
                Text(
                    if (item.status == "В стирке") "🧼 Вернуть" else "🧺 В стирку",
                    style = MaterialTheme.typography.labelSmall
                )
            }
            if (item.status == "В шкафу") {
                IconButton(onClick = onPackClick) {
                    Icon(Icons.Default.AddCircle, contentDescription = "В чемодан", tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (onDeleteClick != null) {
                IconButton(onClick = onDeleteClick) {
                    Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                }
            }
            val (bg, text) = when (item.status) {
                "В шкафу" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                "В поездке" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
            }
            Box(
                modifier = Modifier
                    .background(bg, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(text = item.status, color = text, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

//@Preview(showBackground = true, showSystemUi = true)
//@Composable
//fun CatalogScreenPreview() {
//    val mockViewModel = remember { WardrobeViewModel(WardrobeRepository()) }
//    MaterialTheme { CatalogScreen(viewModel = mockViewModel) }
//}