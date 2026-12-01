package com.wardrobe.mywardrobe

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

object RetrofitClient {

    // ЗАМЕНИТЕ на свою raw-ссылку на wardrobe.json
    const val DATA_URL =
        "https://raw.githubusercontent.com/Pashtetz/wardrobe_data/refs/heads/main/wardrobe.json"

    private val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(logging)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val api: WardrobeApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://raw.githubusercontent.com/")
            .client(client)
            .build()
            .create(WardrobeApi::class.java)
    }
}