plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.splitandmerge.speedtest"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.splitandmerge.speedtest"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1"
        // arm64 for phones. The emulator on GitHub needs -PtestAbi=x86_64
        ndk { abiFilters.add((project.findProperty("testAbi") as String?) ?: "arm64-v8a") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    androidResources { noCompress += "mkv" }
    // The same way of packing the libraries as an ordinary download, to stay under 100 MB
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    // The same FFmpeg package as Video Splitter
    implementation("com.antonkarpenko:ffmpeg-kit-video:2.3.0")
}
