import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val signingProps = Properties().apply {
    val file = rootProject.file("signing.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}

fun signingValue(vararg keys: String): String {
    for (key in keys) {
        signingProps.getProperty(key)?.takeIf { it.isNotBlank() }?.let { return it }
        (findProperty(key) as String?)?.takeIf { it.isNotBlank() }?.let { return it }
        System.getenv(key)?.takeIf { it.isNotBlank() }?.let { return it }
    }
    return ""
}

android {
    namespace = "com.example.saucetracker"
    compileSdk = 34

    val releaseStoreFile = signingValue("STOCK_RELEASE_STORE_FILE", "SAUCE_RELEASE_STORE_FILE")
    val releaseStorePassword = signingValue("STOCK_RELEASE_STORE_PASSWORD", "SAUCE_RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = signingValue("STOCK_RELEASE_KEY_ALIAS", "SAUCE_RELEASE_KEY_ALIAS")
    val releaseKeyPassword = signingValue("STOCK_RELEASE_KEY_PASSWORD", "SAUCE_RELEASE_KEY_PASSWORD")
    val hasReleaseSigning = releaseStoreFile.isNotBlank() &&
        file(releaseStoreFile).isFile &&
        releaseStorePassword.isNotBlank() &&
        releaseKeyAlias.isNotBlank() &&
        releaseKeyPassword.isNotBlank()

    defaultConfig {
        applicationId = "com.roinur.stocktracker"
        minSdk = 26
        targetSdk = 34
        versionCode = 14
        versionName = "1.0"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            val isolatedQa = providers.gradleProperty("stockIsolatedQa").isPresent
            if (isolatedQa) {
                applicationIdSuffix = ".qa"
            }
            versionNameSuffix = if (isolatedQa) "-qa" else "-debug"
            resValue("string", "app_name", if (isolatedQa) "Stock Tracker QA" else "Stock Tracker")
        }
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // Keep release stable while features iterate; avoid R8/resource shrink regressions.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            excludes += "/META-INF/LICENSE.md"
            excludes += "/META-INF/NOTICE.md"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.1")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.85")

    testImplementation("junit:junit:4.13.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
