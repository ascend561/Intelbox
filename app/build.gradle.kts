plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}

// CI knobs (see .github/workflows/build.yml):
//   -Pabis=arm64-v8a            ABIs to package (default: arm64-v8a)
//   -Pskip=ghunt,crosslinked    leave Python package groups out
val abis = (findProperty("abis") as String?)?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
    ?: listOf("arm64-v8a")
val skip = (findProperty("skip") as String?)?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
    ?: emptySet()
fun want(group: String) = "all" !in skip && group !in skip

android {
    namespace = "com.intelbox"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.intelbox"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"
        ndk { abiFilters += abis }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
    androidResources { noCompress += "zip" }
    lint { abortOnError = false; checkReleaseBuilds = false }
}

chaquopy {
    defaultConfig {
        version = "3.10"
        pip {
            options("--prefer-binary")
            if (want("sherlock")) {
                install("pandas==1.5.0")
                install("requests")
                install("requests-futures")
                install("PySocks")
                install("stem")
                install("certifi")
                install("colorama")
                install("tomli")
                install("openpyxl")
            }
            if (want("holehe")) install("holehe")
            if (want("ignorant")) {
                install("ignorant")
                install("phonenumbers")
            }
            if (want("crosslinked")) install("crosslinked")
            if (want("ghunt")) {
                install("numpy<1.25")
                install("httpx>=0.27.2,<0.28")
                install("python-dateutil>=2.9.0.post0,<3.0")
                install("pywavelets")
                install("pillow==11.0.0")
                install("ghunt")
                install("h2")
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.material3:material3:1.5.0-alpha09")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.graphics:graphics-shapes:1.0.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
