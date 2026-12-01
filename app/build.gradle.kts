plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10"
}

android {
    namespace = "com.wardrobe.mywardrobe"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.wardrobe.mywardrobe"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.insert-koin:koin-android:3.5.3")
    implementation("io.insert-koin:koin-androidx-compose:3.5.3")

    // Kotlin BOM: фиксирует kotlin-stdlib ровно под наш Kotlin 2.2.10,
    // чтобы транзитивные зависимости не притянули более новый
    implementation(platform("org.jetbrains.kotlin:kotlin-bom:2.2.10"))

    // DataStore (настройки)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Retrofit + OkHttp (REST)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // kotlinx.serialization (парсинг JSON)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.llamacpp.kotlin)
}
tasks.configureEach {
    if (name.startsWith("merge") && name.endsWith("NativeLibs")) {
        doLast {
            outputs.files.forEach { root ->
                if (root.exists()) {
                    root.walkTopDown()
                        .filter { it.isFile && it.name == "librnllama_v8.so" }
                        .forEach { v8File ->
                            val v82File = v8File.parentFile.resolve("librnllama_v8_2.so")
                            if (v82File.exists()) {
                                v8File.copyTo(v82File, overwrite = true)
                                println("Patched ${v82File.name} with ARMv8.0-compatible librnllama_v8.so")
                            }
                        }
                }
            }
        }
    }
}