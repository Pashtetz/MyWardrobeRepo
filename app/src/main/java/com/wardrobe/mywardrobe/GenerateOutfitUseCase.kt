package com.wardrobe.mywardrobe

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

class GenerateOutfitUseCase(
    private val llmRepository: LlmRepository,
    private val aiOutfitDao: AiOutfitDao,
    private val wardrobeDao: WardrobeDao
) {

    operator fun invoke(
        tripType: String,
        season: String,
        days: Int,
        temperature: String,
        useWardrobe: Boolean,
        forceRefresh: Boolean = false
    ): Flow<AiGenerationState> = flow {
        val cleanTemp = temperature.trim().ifBlank { defaultTemperatureForSeason(season) }
        val cacheKey = buildCacheKey(tripType, season, days, cleanTemp, useWardrobe)

        // 1. Проверяем кэш в Room БД
        if (!forceRefresh) {
            val cached = aiOutfitDao.getByKey(cacheKey)
            if (cached != null) {
                emit(AiGenerationState.Success(text = cached.responseText, isFromCache = true))
                return@flow
            }
        }

        val wardrobeItems = wardrobeDao.getAllItemsFlow().first()

        // 2. Graceful degradation, если модель не загружена или устройство несовместимо
        val modelState = llmRepository.modelLoadState.value
        if (modelState !is ModelLoadState.Loaded) {
            val reason = when (modelState) {
                is ModelLoadState.Incompatible -> modelState.reason
                is ModelLoadState.Error -> modelState.message
                is ModelLoadState.Loading -> "Модель ещё загружается в память"
                else -> "Локальная GGUF-модель не загружена"
            }
            val fallback = buildOfflineFallback(tripType, season, days, cleanTemp, wardrobeItems)
            emit(AiGenerationState.Error(message = reason, fallbackText = fallback))
            return@flow
        }

        // 3. Формируем промпт для Qwen-2.5-Instruct (ChatML) под Вариант 8
        val prompt = buildQwenPrompt(
            tripType = tripType,
            season = season,
            days = days,
            temperature = cleanTemp,
            useWardrobe = useWardrobe,
            wardrobeItems = wardrobeItems
        )

        emit(AiGenerationState.Loading(partialText = ""))
        val accumulated = StringBuilder()
        var failedMessage: String? = null

        llmRepository.generate(prompt).collect { event ->
            when (event) {
                LlmGenerationEvent.Started -> Unit
                is LlmGenerationEvent.Token -> {
                    accumulated.append(event.piece)
                    emit(AiGenerationState.Loading(partialText = postProcess(accumulated.toString())))
                }
                LlmGenerationEvent.Completed -> Unit
                is LlmGenerationEvent.Failed -> {
                    failedMessage = event.message
                }
            }
        }

        if (failedMessage != null) {
            val fallback = buildOfflineFallback(tripType, season, days, cleanTemp, wardrobeItems)
            emit(AiGenerationState.Error(message = failedMessage!!, fallbackText = fallback))
            return@flow
        }

        // 4. Постобработка результата и сохранение в Room кэш
        val finalResult = postProcess(accumulated.toString())
        if (finalResult.isBlank()) {
            val fallback = buildOfflineFallback(tripType, season, days, cleanTemp, wardrobeItems)
            emit(
                AiGenerationState.Error(
                    message = "Модель вернула пустой ответ",
                    fallbackText = fallback
                )
            )
            return@flow
        }

        aiOutfitDao.insert(
            AiOutfitCacheEntity(
                cacheKey = cacheKey,
                tripType = tripType,
                season = season,
                days = days,
                temperature = cleanTemp,
                useWardrobe = useWardrobe,
                prompt = prompt,
                responseText = finalResult
            )
        )

        emit(AiGenerationState.Success(text = finalResult, isFromCache = false))
    }

    private fun buildQwenPrompt(
        tripType: String,
        season: String,
        days: Int,
        temperature: String,
        useWardrobe: Boolean,
        wardrobeItems: List<ItemEntity>
    ): String {
        val targetTag = tripTypeToTag(tripType)
        val matchingWardrobe = if (useWardrobe) {
            wardrobeItems
                .filter { it.status == "В шкафу" && it.season == season }
                .sortedByDescending { it.tagsString.contains(targetTag) }
                .take(10)
                .map { it.name }
        } else {
            emptyList()
        }

        val wardrobeHint = if (matchingWardrobe.isNotEmpty()) {
            " По возможности опирайся на вещи из гардероба: ${matchingWardrobe.joinToString(", ")}."
        } else {
            ""
        }

        val systemInstruction =
            "Ты – стилист. Отвечай на русском языке чётко, структурированно и практично, без лишней воды."

        val userQuery =
            "Поездка: «$tripType», время года: $season, на $days дн., температура $temperature.$wardrobeHint " +
                    "Собери список одежды: 3 верха, 2 низа, обувь, аксессуары и предложи 2-3 стилевых сочетания. " +
                    "Ответ: структурированный список."

        return buildString {
            append("<|im_start|>system\n")
            append(systemInstruction)
            append("<|im_end|>\n")
            append("<|im_start|>user\n")
            append(userQuery)
            append("<|im_end|>\n")
            append("<|im_start|>assistant\n")
        }
    }

    private fun postProcess(raw: String): String {
        return raw
            .replace("<|im_end|>", "")
            .replace("<|endoftext|>", "")
            .replace("<|im_start|>assistant", "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun buildOfflineFallback(
        tripType: String,
        season: String,
        days: Int,
        temperature: String,
        items: List<ItemEntity>
    ): String {
        val tag = tripTypeToTag(tripType)
        val inCloset = items.filter { it.status == "В шкафу" && it.season == season }
        val tagged = inCloset.filter { it.tagsString.contains(tag) }
        val selected = (tagged + inCloset.filterNot { it in tagged }).take(7)

        val itemsBlock = if (selected.isNotEmpty()) {
            selected.joinToString("\n") { "• ${it.name} (${it.lookName}, ${it.weightGrams} г)" }
        } else {
            "• Подходящих вещей со статусом «В шкафу» для сезона «$season» не найдено."
        }

        val tips = when (tripType) {
            "Пляж" -> "Лёгкие натуральные ткани (лён, хлопок), защита от солнца и сменная обувь."
            "Бизнес" -> "Базовая капсула в нейтральных тонах (пиджак/блейзер + универсальные брюки + классическая обувь)."
            "Горы" -> "Принцип многослойности: базовый слой, утепляющий флис/шерсть и ветрозащита."
            else -> "Дышащая спортивная одежда, удобная обувь и запасная футболка."
        }

        return """
            [Резервный офлайн-подбор из вашего гардероба]
            Поездка: $tripType • $season • $days дн. ($temperature)

            Рекомендуемые вещи в наличии:
            $itemsBlock

            Совет стилиста:
            $tips
        """.trimIndent()
    }

    private fun tripTypeToTag(tripType: String): String = when (tripType) {
        "Пляж" -> "beach"
        "Бизнес" -> "business"
        "Горы" -> "mountains"
        "Спорт" -> "sport"
        else -> "casual"
    }

    private fun defaultTemperatureForSeason(season: String): String = when (season) {
        "Зима" -> "-8°C"
        "Весна" -> "+14°C"
        "Лето" -> "+28°C"
        else -> "+10°C"
    }

    private fun buildCacheKey(
        tripType: String,
        season: String,
        days: Int,
        temperature: String,
        useWardrobe: Boolean
    ): String = "$tripType|$season|$days|$temperature|$useWardrobe"
}