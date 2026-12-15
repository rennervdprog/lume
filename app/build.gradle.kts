plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.lume"
    compileSdk = 36

    defaultConfig {
        // Nome decidido 2026-11-20: Solarize, ícone "Sol invertido".
        // applicationId não muda depois de publicar — por isso foi
        // definido antes da primeira publicação.
        applicationId = "app.solarize"
        minSdk = 24
        targetSdk = 36
        versionCode = 47
        versionName = "0.15.16"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Apagar objeto (MI-GAN via ONNX Runtime): o AAR traz
        // .so por ABI; sem filtro o APK universal carrega todas.
        // arm64 + arm32 cobrem os celulares; x86_64 é o emulador
        // dos testes de tela. x86 (32 bits) fica fora.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
            // O .so do ONNX Runtime é grande (12-20 MB por ABI)
            // e sem isto vai SEM compressão dentro do APK
            // (79,7 MB medidos no CI). Comprimido, o download
            // cai ~31 MB; o Android extrai na instalação.
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.palette.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.zxing.core)
    implementation(libs.gpuimage)
    // Remover fundo no aparelho (ML Kit): modelo baixado pelo Play
    // services, ~200 KB no APK, grátis e sem chave.
    implementation(libs.mlkit.subject.segmentation)
    // Retoque de rosto (ML Kit Face Detection): modelo baixado
    // pelo Play services (unbundled, ~0,6 MB no APK), grátis e
    // sem chave. Face Mesh é beta e só bundled (+~6,4 MB).
    implementation(libs.mlkit.face.detection)
    // Apagar objeto (MI-GAN): runtime ONNX no aparelho; o
    // modelo (~28 MB) baixa na primeira abertura da
    // ferramenta, não vai no APK (ver imaging/MiganModel).
    implementation(libs.onnxruntime.android)
    testImplementation(libs.junit)
    // O BOM declarado só em `implementation` não alcança o classpath
    // do androidTest: sem esta linha o Gradle não resolve a versão do
    // ui-test-junit4 (falha da run #11).
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    ksp(libs.androidx.room.compiler)
}
