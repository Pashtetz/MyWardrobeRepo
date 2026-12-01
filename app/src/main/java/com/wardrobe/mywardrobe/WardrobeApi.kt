package com.wardrobe.mywardrobe

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Url

interface WardrobeApi {
    @GET
    suspend fun getItemsRaw(@Url url: String): ResponseBody
}