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
        version = "3.11"
        pip {
            install("sherlock-project")
            install("holehe")
            install("ignorant")          // Intelbox addition: phone-number sibling of holehe (same author)
            install("phonenumbers")      // Intelbox addition: offline phone analysis (pure Python)
            // GHunt's imagehash needs numpy/scipy/PyWavelets/Pillow, which are native wheels. Chaquopy's index ships them;
            // listing them first makes pip take Chaquopy's builds instead of trying (and failing) to compile sdists.
            install("numpy")
            install("scipy")
            install("pywavelets")
            install("pillow")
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
