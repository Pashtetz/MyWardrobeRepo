package com.wardrobe.mywardrobe

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class WardrobeRepository(
    private val dao: WardrobeDao,
    private val remote: WardrobeRemoteDataSource = WardrobeRemoteDataSource()
) {

    // Реактивный поток для UI: любое изменение в БД автоматически обновит экран
    val itemsFlow: Flow<List<UiItem>> = dao.getAllItemsFlow().map { entities ->
        entities.map { it.toUiItem() }
    }

    // Инициализация: если БД пуста, заполняем хардкодом (оффлайн-режим при первом запуске)
    suspend fun initDatabaseIfNeeded() {
        if (dao.getCount() == 0) {
            val hardcoded = buildHardcodedItems()
            dao.insertItems(hardcoded.map { it.toEntity() })
        }
    }

    // Синхронизация с сервером: обновляет серверные поля, сохраняя локальные статусы пользователя
    suspend fun syncWithServer() {
        try {
            val remoteItems = remote.itemsFlow().first()
            val currentEntities = dao.getAllItemsFlow().first()
            val currentMap = currentEntities.associateBy { it.id }

            val toInsert = remoteItems.map { uiItem ->
                val existing = currentMap[uiItem.id]
                ItemEntity(
                    id = uiItem.id,
                    name = uiItem.name,
                    lookName = uiItem.lookName,
                    season = uiItem.season,
                    weightGrams = uiItem.weightGrams,
                    tagsString = uiItem.tags.joinToString(","),
                    isUserCreated = false,
                    status = existing?.status ?: "В шкафу" // Сохраняем старый статус!
                )
            }
            dao.insertItems(toInsert)
        } catch (e: Exception) {
            // Нет сети — ничего не делаем, работаем на локальных данных (harcoded уже в БД)
            // Это и есть offline-first поведение
        }
    }

    suspend fun updateItemStatus(itemId: String, newStatus: String) {
        dao.updateStatus(itemId, newStatus)
    }

    suspend fun deleteItem(itemId: String) {
        dao.deleteItem(itemId)
    }

    suspend fun insertLocalItem(item: UiItem) {
        dao.insertItems(listOf(item.copy(isLocal = true).toEntity()))
    }

    // Фолбэк на случай отсутствия сети при самом первом запуске — все 100 вещей
    private fun buildHardcodedItems(): List<UiItem> {
        val items = mutableListOf<UiItem>()

        val winterTemplates = listOf(
            Triple("Зимняя куртка пуховик", 1800, listOf("mountains", "casual")),
            Triple("Лыжный комбинезон", 2100, listOf("mountains")),
            Triple("Термобелье топы", 250, listOf("mountains", "sport")),
            Triple("Термобелье кальсоны", 250, listOf("mountains", "sport")),
            Triple("Шерстяной свитер плотный", 650, listOf("business", "casual")),
            Triple("Теплые брюки на флисе", 750, listOf("casual", "mountains")),
            Triple("Зимние ботинки кожаные", 1300, listOf("business", "casual")),
            Triple("Лыжные ботинки", 2500, listOf("mountains")),
            Triple("Шапка шерстяная", 120, listOf("mountains", "casual")),
            Triple("Шарф крупной вязки", 200, listOf("casual")),
            Triple("Перчатки горнолыжные", 180, listOf("mountains")),
            Triple("Сноубордическая маска", 150, listOf("mountains")),
            Triple("Шерстяные носки толстые", 90, listOf("mountains", "casual")),
            Triple("Вязаный кардиган", 550, listOf("business", "casual")),
            Triple("Флисовая кофта", 400, listOf("mountains", "sport")),
            Triple("Шерстяное платье", 600, listOf("business")),
            Triple("Теплое худи", 500, listOf("casual", "sport")),
            Triple("Утепленный жилет", 450, listOf("casual", "sport")),
            Triple("Балаклава", 80, listOf("mountains")),
            Triple("Зимнее кашемировое пальто", 1500, listOf("business")),
            Triple("Классический шерстяной костюм", 1200, listOf("business")),
            Triple("Термоноски", 70, listOf("mountains", "sport")),
            Triple("Зимние перчатки кожаные", 100, listOf("business")),
            Triple("Шерстяная юбка", 350, listOf("business")),
            Triple("Утепленные джинсы", 650, listOf("casual"))
        )
        winterTemplates.forEachIndexed { i, item ->
            items.add(UiItem("W_${i+1}", item.first, "В шкафу", "Зимний лук ${i/3 + 1}", "Зима", item.second, item.third))
        }

        val springTemplates = listOf(
            Triple("Ветровка легкая", 450, listOf("casual", "sport")),
            Triple("Кроссовки демисезонные", 850, listOf("casual", "mountains", "sport")),
            Triple("Плащ-дождевик", 320, listOf("casual", "mountains")),
            Triple("Резиновые сапоги", 950, listOf("casual")),
            Triple("Легкий свитшот", 380, listOf("casual", "business")),
            Triple("Джинсы классические", 600, listOf("casual")),
            Triple("Кожаная куртка (косуха)", 1200, listOf("casual")),
            Triple("Демисезонное пальто", 1300, listOf("business")),
            Triple("Рубашка хлопковая", 220, listOf("business", "casual")),
            Triple("Блейзер кэжуал", 650, listOf("business", "casual")),
            Triple("Чиносы", 450, listOf("business", "casual")),
            Triple("Туфли кожаные", 800, listOf("business")),
            Triple("Кеды тканевые", 600, listOf("casual", "sport")),
            Triple("Легкий шарф (палантин)", 100, listOf("casual", "business")),
            Triple("Тренч", 1100, listOf("business")),
            Triple("Спортивные штаны", 400, listOf("sport", "casual")),
            Triple("Худи на молнии", 480, listOf("casual", "sport")),
            Triple("Лонгслив", 200, listOf("casual", "sport", "business")),
            Triple("Кепка демисезонная", 90, listOf("casual", "sport")),
            Triple("Ботильоны", 750, listOf("business")),
            Triple("Платье миди", 400, listOf("business")),
            Triple("Тонкий пуловер", 300, listOf("business", "casual")),
            Triple("Спортивная куртка", 500, listOf("sport")),
            Triple("Зонт автомат", 450, listOf("casual", "business")),
            Triple("Водолазка хлопковая", 250, listOf("business", "casual"))
        )
        springTemplates.forEachIndexed { i, item ->
            items.add(UiItem("SP_${i+1}", item.first, "В шкафу", "Весенний лук ${i/3 + 1}", "Весна", item.second, item.third))
        }

        val summerTemplates = listOf(
            Triple("Шорты карго пляжные", 280, listOf("beach", "casual")),
            Triple("Шлепанцы резиновые", 220, listOf("beach")),
            Triple("Легкая футболка", 140, listOf("beach", "casual", "business", "sport")),
            Triple("Джинсовая куртка", 750, listOf("casual")),
            Triple("Плавательные шорты", 180, listOf("beach")),
            Triple("Купальник раздельный", 120, listOf("beach")),
            Triple("Солнцезащитные очки", 40, listOf("beach", "casual", "business")),
            Triple("Панама хлопковая", 80, listOf("beach", "casual")),
            Triple("Пляжное полотенце", 450, listOf("beach")),
            Triple("Сандалии кожаные", 400, listOf("beach", "casual")),
            Triple("Льняная рубашка", 180, listOf("beach", "business", "casual")),
            Triple("Льняные брюки", 300, listOf("beach", "business", "casual")),
            Triple("Сарафан легкий", 200, listOf("beach", "casual")),
            Triple("Топ на бретелях", 90, listOf("beach", "casual")),
            Triple("Кепка-бейсболка", 90, listOf("beach", "casual", "sport")),
            Triple("Майка борцовка", 110, listOf("sport", "beach")),
            Triple("Спортивные шорты", 160, listOf("sport", "casual")),
            Triple("Соломенная шляпа", 150, listOf("beach")),
            Triple("Легкие хлопковые шорты", 200, listOf("casual", "beach")),
            Triple("Футболка поло", 180, listOf("business", "casual")),
            Triple("Пляжная сумка", 300, listOf("beach")),
            Triple("Тонкие носки (5 пар)", 100, listOf("casual", "sport")),
            Triple("Эспадрильи", 350, listOf("beach", "casual")),
            Triple("Пляжная туника", 150, listOf("beach")),
            Triple("Мини-юбка летняя", 180, listOf("casual"))
        )
        summerTemplates.forEachIndexed { i, item ->
            items.add(UiItem("SU_${i+1}", item.first, "В шкафу", "Летний лук ${i/3 + 1}", "Лето", item.second, item.third))
        }

        val autumnTemplates = listOf(
            Triple("Осеннее плотное пальто", 1450, listOf("business")),
            Triple("Ботинки кожаные высокие", 1150, listOf("casual", "business")),
            Triple("Пиджак классический серый", 800, listOf("business")),
            Triple("Классические брюки", 520, listOf("business")),
            Triple("Плотные джинсы осень", 650, listOf("casual")),
            Triple("Анорак непромокаемый", 550, listOf("mountains", "casual")),
            Triple("Треккинговые ботинки", 1400, listOf("mountains")),
            Triple("Вязаная шапка бини", 100, listOf("casual", "mountains")),
            Triple("Кожаные перчатки осень", 90, listOf("business", "casual")),
            Triple("Объемный шарф-хомут", 250, listOf("casual")),
            Triple("Свитер с высоким горлом", 580, listOf("casual", "business")),
            Triple("Стеганый жилет", 420, listOf("casual", "sport")),
            Triple("Плащ длинный (макинтош)", 1250, listOf("business")),
            Triple("Хлопковый свитшот", 400, listOf("casual")),
            Triple("Походный рюкзак 40л", 1200, listOf("mountains")),
            Triple("Парка теплая", 1600, listOf("casual", "mountains")),
            Triple("Джемпер V-образный", 320, listOf("business")),
            Triple("Брюки вельветовые", 580, listOf("casual", "business")),
            Triple("Спортивный костюм на флисе", 900, listOf("sport", "casual")),
            Triple("Непромокаемые штаны", 400, listOf("mountains")),
            Triple("Шерстяной берет", 110, listOf("casual")),
            Triple("Ремень кожаный", 150, listOf("business", "casual")),
            Triple("Зонт-трость", 600, listOf("business")),
            Triple("Осенние кеды высокие", 750, listOf("casual")),
            Triple("Кардиган на пуговицах", 480, listOf("business", "casual"))
        )
        autumnTemplates.forEachIndexed { i, item ->
            items.add(UiItem("A_${i+1}", item.first, "В шкафу", "Осенний лук ${i/3 + 1}", "Осень", item.second, item.third))
        }

        return items
    }
}