package com.wardrobe.mywardrobe

import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { WardrobeRepository() }
    viewModel { WardrobeViewModel(get()) }
}
