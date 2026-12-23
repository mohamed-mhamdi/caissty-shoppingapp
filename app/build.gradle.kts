plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.example.myapplication"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.myapplication"
        minSdk = 29 // Securite (MobSF) : Android 10+ recoit encore des correctifs, 7.0 non
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        buildConfigField("boolean", "CLASSROOM_DEMO", "false")

        // APK de test pour telephones Android : evite d'embarquer les grosses
        // bibliotheques IA x86 reservees aux emulateurs.
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        create("demo") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-demo"
            // Securite (MobSF) : pas de debogage, meme pour la demo
            isDebuggable = false
            isJniDebuggable = false
            matchingFallbacks += listOf("debug")
            buildConfigField("boolean", "CLASSROOM_DEMO", "true")
            resValue("string", "app_name", "Caissty Démo")
        }
        release {
            // Securite (MobSF) : signature release (keystore hors Git, mots de passe en variables d'environnement)
            System.getenv("CAISSTY_KEYSTORE")?.let { ks ->
                signingConfig = signingConfigs.create("caisstyRelease") {
                    storeFile = file(ks)
                    storePassword = System.getenv("CAISSTY_KS_PASS")
                    keyAlias = System.getenv("CAISSTY_KEY_ALIAS") ?: "caissty"
                    keyPassword = System.getenv("CAISSTY_KEY_PASS")
                }
            }
            isDebuggable = false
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
        buildConfig = true
        resValues = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)

    // CameraX
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.mlkit.vision)

    // ML Kit
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.mlkit.text.recognition)

    // Reconnaissance visuelle locale (le modele et l'index sont inclus dans l'APK)
    implementation(libs.mediapipe.tasks.vision)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // MPAndroidChart retire : jamais utilise, et JitPack fait souvent echouer le build

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Retrofit & OkHttp
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    // Security & Navigation
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.gson)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
