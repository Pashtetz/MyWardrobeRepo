package com.wardrobe.mywardrobe

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class WardrobeViewModel(private val repository: WardrobeRepository) : ViewModel() {

    private val _searchText = MutableStateFlow("")
    val searchText: StateFlow<String> = _searchText.asStateFlow()

    private val _selectedStatusFilter = MutableStateFlow<String?>(null)
    val selectedStatusFilter: StateFlow<String?> = _selectedStatusFilter.asStateFlow()

    private val _suitcaseState = MutableStateFlow(TripSuitcase())
    val suitcaseState: StateFlow<TripSuitcase> = _suitcaseState.asStateFlow()

    // Динамический список всех вещей в гардеробе (чтобы менять статусы на лету)
    private val _wardrobeItems = MutableStateFlow(repository.getAllItems())
    val wardrobeItems: StateFlow<List<UiItem>> = _wardrobeItems.asStateFlow()

    fun updateSearchText(text: String) { _searchText.value = text }
    fun toggleStatusFilter(status: String) { _selectedStatusFilter.update { if (it == status) null else status } }

    // Строгая автогенерация: ровно 5 тематических вещей под каждую комбинацию
    fun autoPackSuitcase(tripType: String, weather: String) {
        val allItems = _wardrobeItems.value

        // Сначала сбрасываем старый багаж и возвращаем вещам статус "В шкафу"
        _wardrobeItems.update { list ->
            list.map { item ->
                if (item.status == "В поездке") item.copy(status = "В шкафу") else item
            }
        }

        val targetTag = when (tripType) {
            "Пляж" -> "beach"
            "Бизнес" -> "business"
            "Горы" -> "mountains"
            "Спорт" -> "sport"
            else -> "casual"
        }

        // Фильтруем: вещь должна соответствовать сезону И иметь нужный тег
        // Если вещей не хватает, добираем подходящие по сезону
        val matchingItems = allItems.filter { it.season == weather && it.tags.contains(targetTag) }
        val fallbackItems = allItems.filter { it.season == weather && !it.tags.contains(targetTag) }

        val finalFive = (matchingItems + fallbackItems).take(5)

        // Обновляем статусы этих 5 вещей в гардеробе на "В поездке"
        _wardrobeItems.update { list ->
            list.map { item ->
                if (finalFive.any { it.id == item.id }) item.copy(status = "В поездке") else item
            }
        }

        _suitcaseState.update { current ->
            current.copy(
                tripType = tripType,
                weatherCondition = weather,
                packedItems = finalFive.map { it.copy(status = "В поездке") }
            )
        }
    }

    // Ручное изменение числового лимита веса
    fun changeWeightLimit(limitKg: Int) {
        if (limitKg > 0) {
            _suitcaseState.update { it.copy(weightLimitKg = limitKg) }
        }
    }

    // Удаление вещи из чемодана (возвращает статус "В шкафу")
    fun removeItemFromSuitcase(item: UiItem) {
        _suitcaseState.update { current ->
            current.copy(packedItems = current.packedItems.filter { it.id != item.id })
        }
        updateItemStatus(item.id, "В шкафу")
    }

    // Ручное добавление вещи в чемодан (из любого экрана)
    fun addItemToSuitcase(item: UiItem) {
        val currentPacked = _suitcaseState.value.packedItems
        if (!currentPacked.any { it.id == item.id }) {
            val updatedItem = item.copy(status = "В поездке")
            _suitcaseState.update { it.copy(packedItems = currentPacked + updatedItem) }
            updateItemStatus(item.id, "В поездке")
        }
    }

    // Очистить весь багаж разом
    fun clearAllSuitcase() {
        val packedIds = _suitcaseState.value.packedItems.map { it.id }
        _suitcaseState.update { it.copy(packedItems = emptyList()) }

        // Всем упакованным вещам возвращаем статус "В шкафу"
        _wardrobeItems.update { list ->
            list.map { item ->
                if (packedIds.contains(item.id)) item.copy(status = "В шкафу") else item
            }
        }
    }

    // Смена статуса вещи (В шкафу / В стирке)
    fun toggleWashingStatus(item: UiItem) {
        val newStatus = if (item.status == "В стирке") "В шкафу" else "В стирке"

        // Если вещь отправляют в стирку, её нужно убрать из чемодана
        if (newStatus == "В стирке") {
            _suitcaseState.update { current ->
                current.copy(packedItems = current.packedItems.filter { it.id != item.id })
            }
        }
        updateItemStatus(item.id, newStatus)
    }

    private fun updateItemStatus(itemId: String, newStatus: String) {
        _wardrobeItems.update { list ->
            list.map { item ->
                if (item.id == itemId) item.copy(status = newStatus) else item
            }
        }
        // Синхронизируем статус внутри чемодана, если вещь там находится
        _suitcaseState.update { current ->
            current.copy(packedItems = current.packedItems.map { item ->
                if (item.id == itemId) item.copy(status = newStatus) else item
            })
        }
    }
}
