package com.wardrobe.mywardrobe

import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    // DataStore
    single { SettingsDataStore(androidContext()) }
    single { SettingsRepository(get()) }

    // Room Database & DAOs
    single { WardrobeDatabase.getDatabase(androidContext()) }
    single { get<WardrobeDatabase>().wardrobeDao() }
    single { get<WardrobeDatabase>().aiOutfitDao() }

    // Network
    single { RetrofitClient.api }
    single { WardrobeRemoteDataSource(get()) }

    // Repository
    single { WardrobeRepository(get(), get()) }

    // On-Device LLM (Lab 5)
    single { DeviceCompatibilityChecker(androidContext()) }
    single<LlmRepository> { LlmRepositoryImpl(androidContext().contentResolver, get()) }
    factory { GenerateOutfitUseCase(get(), get(), get()) }

    // Voice STT + TTS (Lab 6)
    factory<VoiceRepository> { VoiceRepositoryImpl(androidContext()) }
    factory { ParseVoiceLuggageUseCase(get()) }

    // ViewModels
    viewModel { SettingsViewModel(get()) }
    viewModel { WardrobeViewModel(get()) }
    viewModel { AiStylistViewModel(androidContext().contentResolver, get(), get(), get(), get()) }
    viewModel { VoiceViewModel(get(), get(), get()) }
}