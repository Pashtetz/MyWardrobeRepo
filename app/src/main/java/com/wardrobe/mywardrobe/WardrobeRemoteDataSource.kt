package com.wardrobe.mywardrobe

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

class WardrobeRemoteDataSource(
    private val api: WardrobeApi = RetrofitClient.api
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun itemsFlow(): Flow<List<UiItem>> = flow {
        val text = api.getItemsRaw(RetrofitClient.DATA_URL).string()
        val dtos = json.decodeFromString<List<ItemDto>>(text)
        emit(dtos.map { it.toUiItem() })
    }.flowOn(Dispatchers.IO)
}