package com.wardrobe.mywardrobe

import kotlinx.coroutines.flow.first

class ParseVoiceLuggageUseCase(
    private val wardrobeDao: WardrobeDao
) {

    private val numberWords = mapOf(
        "один" to 1, "одна" to 1, "одну" to 1, "одно" to 1,
        "два" to 2, "две" to 2, "двое" to 2,
        "три" to 3, "трое" to 3,
        "четыре" to 4, "четверо" to 4,
        "пять" to 5, "пятеро" to 5,
        "шесть" to 6, "семь" to 7, "восемь" to 8, "девять" to 9, "десять" to 10
    )

    private val stopWords = setOf(
        "возьму", "беру", "положи", "добавь", "нужно", "надо", "мне",
        "поездка", "поездку", "чемодан", "пожалуйста", "для", "в", "на",
        "штука", "штуки", "штук", "шт", "пара", "пары", "пару"
    )

    suspend operator fun invoke(rawText: String, weightLimitKg: Int): VoiceWeightResult {
        val allItems = wardrobeDao.getAllItemsFlow().first().map { it.toUiItem() }

        val segments = splitIntoItemSegments(rawText)
        val matchedMap = linkedMapOf<String, MatchedVoiceItem>()
        val unmatched = mutableListOf<String>()

        for (segment in segments) {
            val (quantity, cleanWords) = extractQuantityAndWords(segment)
            if (cleanWords.isEmpty()) continue

            val found = findBestMatchingItem(cleanWords, allItems)
            if (found != null) {
                val existing = matchedMap[found.id]
                matchedMap[found.id] = if (existing != null) {
                    existing.copy(quantity = existing.quantity + quantity)
                } else {
                    MatchedVoiceItem(item = found, quantity = quantity)
                }
            } else {
                unmatched.add(segment.trim())
            }
        }

        val matchedList = matchedMap.values.toList()
        val totalGrams = matchedList.sumOf { it.totalWeightGrams }
        val spokenSummary = buildSpokenSummary(matchedList, totalGrams, weightLimitKg)

        return VoiceWeightResult(
            rawText = rawText,
            matchedItems = matchedList,
            unmatchedTokens = unmatched,
            totalWeightGrams = totalGrams,
            weightLimitKg = weightLimitKg,
            spokenSummary = spokenSummary
        )
    }

    private fun splitIntoItemSegments(rawText: String): List<String> {
        val normalized = rawText
            .lowercase()
            .replace('ё', 'е')
            .replace(Regex("[.!?;]+"), ",")
            .replace(Regex("\\s+(?:а также|плюс|еще|и)\\s+"), ",")
            // Если пользователь перечислил подряд с цифрами: "2 футболки 3 носки"
            .replace(Regex("(?<=\\D)\\s+(?=\\d+\\s)"), ",")

        return normalized
            .split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun extractQuantityAndWords(segment: String): Pair<Int, List<String>> {
        val rawTokens = segment.split(Regex("\\s+")).filter { it.isNotBlank() }
        var quantity = 1
        val contentWords = mutableListOf<String>()

        for (token in rawTokens) {
            val clean = token.replace(Regex("[^а-яa-z0-9-]"), "")
            if (clean.isBlank()) continue

            val digit = clean.toIntOrNull()
            if (digit != null && digit in 1..99 && contentWords.isEmpty()) {
                quantity = digit
                continue
            }

            val wordNum = numberWords[clean]
            if (wordNum != null && contentWords.isEmpty()) {
                quantity = wordNum
                continue
            }

            if (clean in stopWords) continue
            contentWords.add(clean)
        }
        return quantity to contentWords
    }

    private fun findBestMatchingItem(spokenWords: List<String>, allItems: List<UiItem>): UiItem? {
        val spokenQuery = spokenWords.joinToString(" ")
        val spokenStems = spokenWords.map { stemRussianWord(it) }

        var bestItem: UiItem? = null
        var bestScore = 0.0

        for (item in allItems) {
            val itemNameLower = item.name.lowercase().replace('ё', 'е')
            val itemWords = itemNameLower
                .split(Regex("[\\s()/-]+"))
                .filter { it.length >= 2 }
            val itemStems = itemWords.map { stemRussianWord(it) }

            var score = 0.0
            if (itemNameLower == spokenQuery) {
                score += 100.0
            } else if (itemNameLower.contains(spokenQuery) || spokenQuery.contains(itemNameLower)) {
                score += 40.0
            }

            var matchedWordsCount = 0
            for (sStem in spokenStems) {
                val hasStemMatch = itemStems.any { iStem ->
                    iStem == sStem ||
                            (sStem.length >= 4 && iStem.startsWith(sStem)) ||
                            (iStem.length >= 4 && sStem.startsWith(iStem))
                }
                if (hasStemMatch) {
                    matchedWordsCount++
                }
            }

            if (matchedWordsCount == 0) continue

            // Требуем совпадения всех ключевых слов или хотя бы существенного пересечения
            val spokenCoverage = matchedWordsCount.toDouble() / spokenStems.size
            val itemCoverage = matchedWordsCount.toDouble() / itemStems.size.coerceAtLeast(1)

            score += matchedWordsCount * 15.0 + spokenCoverage * 20.0 + itemCoverage * 10.0
            if (item.status == "В шкафу") score += 1.0

            if (score > bestScore && (spokenCoverage >= 0.5 || matchedWordsCount >= 1 && spokenStems.size == 1)) {
                bestScore = score
                bestItem = item
            }
        }
        return bestItem
    }

    private fun stemRussianWord(word: String): String {
        if (word.length <= 3) return word
        val suffixes = listOf(
            "ами", "ями", "ого", "его", "ому", "ему", "ыми", "ими",
            "ой", "ей", "ий", "ый", "ая", "яя", "ое", "ее", "ые", "ие",
            "ов", "ев", "ам", "ям", "ах", "ях", "ом", "ем",
            "у", "ю", "а", "я", "ы", "и", "е", "о", "ь"
        )
        for (s in suffixes) {
            if (word.endsWith(s) && word.length - s.length >= 3) {
                return word.dropLast(s.length)
            }
        }
        return word
    }

    private fun buildSpokenSummary(
        matched: List<MatchedVoiceItem>,
        totalGrams: Int,
        weightLimitKg: Int
    ): String {
        if (matched.isEmpty()) {
            return "Не удалось найти названные вещи в вашем гардеробе. Попробуйте назвать конкретные предметы одежды."
        }

        val itemsCount = matched.sumOf { it.quantity }
        val weightPhrase = formatWeightRussian(totalGrams)
        val limitGrams = weightLimitKg * 1000
        val limitSentence = if (totalGrams > limitGrams) {
            "Внимание: общий вес превышает лимит в ${pluralize(weightLimitKg, "килограмм", "килограмма", "килограммов")}."
        } else {
            "Вес укладывается в лимит ${pluralize(weightLimitKg, "килограмм", "килограмма", "килограммов")}."
        }

        return "Распознано ${pluralize(itemsCount, "вещь", "вещи", "вещей")}. Общий вес составляет $weightPhrase. $limitSentence"
    }

    private fun formatWeightRussian(totalGrams: Int): String {
        val kg = totalGrams / 1000
        val grams = totalGrams % 1000
        return when {
            kg == 0 -> pluralize(grams, "грамм", "грамма", "граммов")
            grams == 0 -> pluralize(kg, "килограмм", "килограмма", "килограммов")
            else -> "${pluralize(kg, "килограмм", "килограмма", "килограммов")} ${pluralize(grams, "грамм", "грамма", "граммов")}"
        }
    }

    private fun pluralize(n: Int, one: String, few: String, many: String): String {
        val mod100 = n % 100
        val mod10 = n % 10
        val form = when {
            mod100 in 11..19 -> many
            mod10 == 1 -> one
            mod10 in 2..4 -> few
            else -> many
        }
        return "$n $form"
    }
}