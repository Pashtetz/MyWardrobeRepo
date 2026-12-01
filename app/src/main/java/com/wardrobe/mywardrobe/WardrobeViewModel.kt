package com.wardrobe.mywardrobe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class WardrobeViewModel(private val repository: WardrobeRepository) : ViewModel() {

    private val _searchText = MutableStateFlow("")
    val searchText: StateFlow<String> = _searchText.asStateFlow()

    private val _selectedStatusFilter = MutableStateFlow<String?>(null)
    val selectedStatusFilter: StateFlow<String?> = _selectedStatusFilter.asStateFlow()

    private val _suitcaseState = MutableStateFlow(TripSuitcase())
    val suitcaseState: StateFlow<TripSuitcase> = _suitcaseState.asStateFlow()

    private val _wardrobeItems = MutableStateFlow<List<UiItem>>(emptyList())
    val wardrobeItems: StateFlow<List<UiItem>> = _wardrobeItems.asStateFlow()

    // Состояние синхронизации для баннера
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    init {
        // Подписываемся на реактивный поток из БД
        viewModelScope.launch {
            repository.itemsFlow.collect { items ->
                _wardrobeItems.value = items
            }
        }
        // Инициализируем БД при первом запуске
        viewModelScope.launch { repository.initDatabaseIfNeeded() }
        // Запускаем синхронизацию с сервером
        syncWithServer()
    }

    // Синхронизация каталога с сервером
    fun syncWithServer() {
        viewModelScope.launch {
            _syncState.value = SyncState.Loading
            try {
                repository.syncWithServer()
                _syncState.value = SyncState.Success(_wardrobeItems.value.size)
            } catch (e: Exception) {
                _syncState.value = SyncState.Error(e.message ?: "Ошибка сети")
            }
        }
    }

    fun updateSearchText(text: String) { _searchText.value = text }

    fun toggleStatusFilter(status: String) {
        _selectedStatusFilter.update { if (it == status) null else status }
    }

    fun autoPackSuitcase(tripType: String, weather: String) {
        val allItems = _wardrobeItems.value

        // Сбрасываем старый багаж
        val previouslyPackedIds = allItems.filter { it.status == "В поездке" }.map { it.id }
        _wardrobeItems.update { list ->
            list.map { if (it.status == "В поездке") it.copy(status = "В шкафу") else it }
        }
        viewModelScope.launch {
            previouslyPackedIds.forEach { repository.updateItemStatus(it, "В шкафу") }
        }

        val targetTag = when (tripType) {
            "Пляж" -> "beach"
            "Бизнес" -> "business"
            "Горы" -> "mountains"
            "Спорт" -> "sport"
            else -> "casual"
        }

        val matching = allItems.filter { it.season == weather && it.tags.contains(targetTag) && it.status == "В шкафу" }
        val fallback = allItems.filter { it.season == weather && !it.tags.contains(targetTag) && it.status == "В шкафу" }
        val finalFive = (matching + fallback).take(5)

        _wardrobeItems.update { list ->
            list.map { item ->
                if (finalFive.any { it.id == item.id }) item.copy(status = "В поездке") else item
            }
        }
        viewModelScope.launch {
            finalFive.forEach { repository.updateItemStatus(it.id, "В поездке") }
        }

        _suitcaseState.update { current ->
            current.copy(
                tripType = tripType,
                weatherCondition = weather,
                packedItems = finalFive.map { it.copy(status = "В поездке") }
            )
        }
    }

    fun changeWeightLimit(limitKg: Int) {
        if (limitKg > 0) _suitcaseState.update { it.copy(weightLimitKg = limitKg) }
    }

    fun removeItemFromSuitcase(item: UiItem) {
        _suitcaseState.update { current ->
            current.copy(packedItems = current.packedItems.filter { it.id != item.id })
        }
        updateItemStatus(item.id, "В шкафу")
    }

    fun addItemToSuitcase(item: UiItem) {
        val currentPacked = _suitcaseState.value.packedItems
        if (!currentPacked.any { it.id == item.id }) {
            _suitcaseState.update { it.copy(packedItems = currentPacked + item.copy(status = "В поездке")) }
            updateItemStatus(item.id, "В поездке")
        }
    }

    fun clearAllSuitcase() {
        val packedIds = _suitcaseState.value.packedItems.map { it.id }
        _suitcaseState.update { it.copy(packedItems = emptyList()) }
        _wardrobeItems.update { list ->
            list.map { if (packedIds.contains(it.id)) it.copy(status = "В шкафу") else it }
        }
        viewModelScope.launch {
            packedIds.forEach { repository.updateItemStatus(it, "В шкафу") }
        }
    }

    fun toggleWashingStatus(item: UiItem) {
        val newStatus = if (item.status == "В стирке") "В шкафу" else "В стирке"
        if (newStatus == "В стирке") {
            _suitcaseState.update { current ->
                current.copy(packedItems = current.packedItems.filter { it.id != item.id })
            }
        }
        updateItemStatus(item.id, newStatus)
    }

    fun addLocalItem(name: String, season: String, weightGrams: Int, tags: List<String>, lookName: String) {
        if (name.isBlank()) return
        val newItem = UiItem(
            id = "local_${UUID.randomUUID()}",
            name = name.trim(),
            status = "В шкафу",
            lookName = lookName.ifBlank { "Мои вещи" },
            season = season,
            weightGrams = weightGrams,
            tags = tags.ifEmpty { listOf("casual") },
            isLocal = true
        )
        viewModelScope.launch { repository.insertLocalItem(newItem) }
    }

    fun deleteLocalItem(item: UiItem) {
        if (!item.isLocal) return
        _suitcaseState.update { current ->
            current.copy(packedItems = current.packedItems.filter { it.id != item.id })
        }
        viewModelScope.launch { repository.deleteItem(item.id) }
    }

    // Импорт чемодана из JSON-файла
    fun importSuitcase(export: SuitcaseExport) {
        val importedItems = export.items.map { it.toUiItem() }
        val importedIds = importedItems.map { it.id }.toSet()

        viewModelScope.launch {
            val currentItems = _wardrobeItems.value
            val existingIds = currentItems.map { it.id }.toSet()

            currentItems.forEach { item ->
                when {
                    item.id in importedIds -> repository.updateItemStatus(item.id, "В поездке")
                    item.status == "В поездке" -> repository.updateItemStatus(item.id, "В шкафу")
                }
            }

            val newItems = importedItems.filter { it.id !in existingIds }
            newItems.forEach { repository.insertLocalItem(it) }
        }

        _suitcaseState.value = TripSuitcase(
            tripType = export.tripType,
            weatherCondition = export.weatherCondition,
            weightLimitKg = export.weightLimitKg,
            packedItems = importedItems
        )
    }

    private fun updateItemStatus(itemId: String, newStatus: String) {
        _wardrobeItems.update { list ->
            list.map { if (it.id == itemId) it.copy(status = newStatus) else it }
        }
        _suitcaseState.update { current ->
            current.copy(packedItems = current.packedItems.map { item ->
                if (item.id == itemId) item.copy(status = newStatus) else item
            })
        }
        viewModelScope.launch { repository.updateItemStatus(itemId, newStatus) }
    }
}