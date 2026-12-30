import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
}

// The key and its password are not in the repo. They are in secrets/, which git ignores. AGENTS.md, section 3E,
// lists what the file holds.
val signingDetails = Properties().apply {
    val file = rootProject.file("secrets/keystore.properties").takeIf { it.isFile } ?: rootProject.file("keystore.properties")
    // Files saved on Windows can start with an invisible mark that would become part of the first name
    if (file.isFile) load(file.readText().removePrefix("\uFEFF").reader())
}
val releaseKey: File? = listOfNotNull(
    signingDetails.getProperty("storeFile"), "secrets/keystore.jks", "keystore.jks", "app/keystore.jks"
).map { rootProject.file(it) }.firstOrNull { it.length() > 0 }
val releaseKeyPassword: String? = signingDetails.getProperty("storePassword")

val missingForRelease = listOfNotNull(
    "the key file secrets/keystore.jks".takeIf { releaseKey == null },
    "storePassword in secrets/keystore.properties".takeIf { releaseKeyPassword.isNullOrBlank() }
)
val canSignRelease = missingForRelease.isEmpty()
if (!canSignRelease && project.hasProperty("requireReleaseKey")) {
    throw GradleException("This release can't be signed. Missing: " + missingForRelease.joinToString(" and "))
}

android {
    namespace = "com.splitandmerge.mkvslice"
    compileSdk = 35
    useLibrary("android.test.mock")

    defaultConfig {
        applicationId = "com.splitandmerge.mkvslice"
        minSdk = 26
        targetSdk = 35
        versionCode = 21
        versionName = "0.0.20"

        testInstrumentationRunner = "com.splitandmerge.mkvslice.HiltTestRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        ndk {
            abiFilters.add("arm64-v8a")
        }

        buildConfigField("String", "UPDATE_CHECK_URL", "\"https://raw.githubusercontent.com/worlon-code/splitandmerge/main/\"")
    }

    signingConfigs {
        if (canSignRelease) {
            create("release") {
                storeFile = releaseKey
                storePassword = releaseKeyPassword
                keyAlias = signingDetails.getProperty("keyAlias", "releasekey")
                keyPassword = signingDetails.getProperty("keyPassword", releaseKeyPassword)
            }
        }
    }

    buildTypes {
        release {
            // Without the key, a local build still works. It can't be installed over a real release.
            signingConfig = signingConfigs.getByName(if (canSignRelease) "release" else "debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false

            // Adds a second set of native libraries to a test build only, for example
            // -PtestAbi=x86_64 for the emulators on GitHub, which can't run FFmpeg's arm64 code.
            (project.findProperty("testAbi") as String?)?.let { abi ->
                ndk { abiFilters.add(abi) }
            }
        }
        // The code of a release, in place of the installed test app, to time its scrolling. For this branch only.
        create("speed") {
            initWith(getByName("release"))
            applicationIdSuffix = ".debug"
            signingConfig = signingConfigs.getByName("debug")
            isProfileable = true
            matchingFallbacks += "release"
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/LICENSE-notice.md"
        }
    }

    sourceSets {
        getByName("androidTest") {
            assets.srcDirs(files("$projectDir/schemas"))
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose BOM & UI
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    // Navigation & Lifecycle
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Hilt DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Room DB
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Kotlin Serialization JSON
    implementation(libs.kotlinx.serialization.json)

    // Storage Access Framework helper
    implementation(libs.androidx.documentfile)

    // Preferences DataStore
    implementation(libs.androidx.datastore.preferences)

    // Network (Retrofit + OkHttp)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)

    // Logging
    implementation(libs.timber)

    // FFmpeg Engine — com.antonkarpenko:ffmpeg-kit-video:2.3.0 (LGPL 3.0 only, with dav1d for AV1)
    implementation(libs.ffmpeg.kit)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.okhttp.tls)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

