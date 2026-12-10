plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}

// CI knobs (see .github/workflows/build.yml):
//   -Pabis=arm64-v8a            ABIs to package (default: arm64-v8a,x86_64)
//   -Pskip=ghunt,crosslinked    leave some Python packages out (groups: sherlock, holehe, ignorant, crosslinked, ghunt, all)
val abis = (findProperty("abis") as String?)?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: listOf("arm64-v8a", "x86_64")
val skip = (findProperty("skip") as String?)?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
fun want(group: String) = "all" !in skip && group !in skip

android {
    namespace = "com.intelbox"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.intelbox"; minSdk = 26; targetSdk = 36; versionCode = 2; versionName = "2.0"
        ndk { abiFilters += abis }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { useLegacyPackaging = true } }   // extracts libs so libfindomain.so / libdcelauncher.so can be exec'd from nativeLibraryDir
    androidResources { noCompress += "zip" }              // don't re-compress the embedded .NET runtime
    lint { abortOnError = false; checkReleaseBuilds = false }
}

chaquopy {
    defaultConfig {
        version = "3.11"
        pip {
            if (want("sherlock")) install("sherlock-project")
            if (want("holehe")) install("holehe")
            if (want("ignorant")) {
                install("ignorant")          // Intelbox addition: phone-number sibling of holehe (same author)
                install("phonenumbers")      // Intelbox addition: offline phone analysis (pure Python)
            }
            if (want("crosslinked")) install("crosslinked")
            if (want("ghunt")) {
                // GHunt's imagehash needs numpy/scipy/PyWavelets/Pillow (native wheels). Listing them first makes pip take
                // Chaquopy's prebuilt Android wheels instead of trying to compile sdists.
                install("numpy")
                install("scipy")
                install("pywavelets")
                install("pillow")
                install("ghunt")
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))   // pins material3 1.4.0 (Kotlin 2.0.21 compatible)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.graphics:graphics-shapes:1.0.1")             // MaterialShapes.toShape() (expressive shapes)
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
