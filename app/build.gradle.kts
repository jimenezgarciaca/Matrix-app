plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val appVersionName: String by rootProject.extra
val appVersionCode: Int by rootProject.extra

android {
    namespace = "io.github.jimenezgarciaca.charla"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.jimenezgarciaca.charla"
        minSdk = 31
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        // El Pixel 8 solo ejecuta código de 64 bits.
        ndk { abiFilters += "arm64-v8a" }
    }

    // Firma de release: el workflow deja el almacén en un temporal del runner.
    val almacen = System.getenv("SIGNING_KEYSTORE_PATH")?.let { file(it) }
    signingConfigs {
        create("release") {
            if (almacen != null) {
                storeFile = almacen
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = "charla"
                keyPassword = System.getenv("SIGNING_STORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (almacen != null && almacen.exists()) signingConfig = signingConfigs["release"]
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    androidResources {
        localeFilters += listOf("es", "en")
    }

    packaging {
        resources.excludes += listOf("DebugProbesKt.bin")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        optIn.add("kotlin.time.ExperimentalTime")
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.material3)
    implementation(platform(libs.trixnity.bom))
    implementation(libs.trixnity.client)
    implementation(libs.trixnity.repository.room)
    implementation(libs.trixnity.media.okio)
    implementation(libs.trixnity.cryptodriver.vodozemac)
    implementation(libs.sqlitenity.encrypted.driver)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.androidx.work)
    implementation(libs.androidx.core)
    testImplementation(libs.junit)
}
