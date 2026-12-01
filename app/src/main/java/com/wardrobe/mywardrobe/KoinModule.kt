package com.wardrobe.mywardrobe

import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    // DataStore
    single { SettingsDataStore(androidContext()) }
    single { SettingsRepository(get()) }

    // Room Database & DAO
    single { WardrobeDatabase.getDatabase(androidContext()) }
    single { get<WardrobeDatabase>().wardrobeDao() }

    // Network
    single { RetrofitClient.api }
    single { WardrobeRemoteDataSource(get()) }

    // Repository получает и DAO, и Remote
    single { WardrobeRepository(get(), get()) }

    // ViewModels
    viewModel { SettingsViewModel(get()) }
    viewModel { WardrobeViewModel(get()) }
}