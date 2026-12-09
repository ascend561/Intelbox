plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}
android {
    namespace = "com.intelbox"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.intelbox"; minSdk = 26; targetSdk = 36; versionCode = 2; versionName = "2.0"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { useLegacyPackaging = true } }   // lets libfindomain.so / libdce.so be executed from nativeLibraryDir
    androidResources { noCompress += "zip" }              // don't re-compress the embedded .NET runtime
    lint { abortOnError = false; checkReleaseBuilds = false }
}
chaquopy {
    defaultConfig {
        version = "3.10"
        pip {
            // Native packages with Android wheels
            install("numpy==1.26.2")
            install("scipy==1.8.1")
            install("pywavelets==1.1.1")
            install("pillow")
            install("pandas==2.1.3")   // highest version with an Android wheel

            // Pure-Python deps needed by sherlock-project
            install("certifi")
            install("colorama")
            install("PySocks")
            install("requests")
            install("requests-futures")
            install("stem")
            install("openpyxl")
            install("tomli")

            // Install sherlock without letting it pull a newer pandas
            options("--no-deps")
            install("sherlock-project")

            // Other packages
            install("holehe")
            install("ignorant")
            install("phonenumbers")
            install("ghunt")
            install("crosslinked")
        }
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
