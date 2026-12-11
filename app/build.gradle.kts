import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.baselineprofile)
}

/*
 * Release signing (Snapsi 1.0.0+). The keystore and its passwords live OUTSIDE the project, in
 * C:\Users\<user>\SnapsiKeys\ (see docs/RELEASE.md). Path of keystore.properties: Gradle property
 * `snapsi.keystoreProperties`, else environment variable SNAPSI_KEYSTORE_PROPERTIES, else
 * <user home>/SnapsiKeys/keystore.properties. Without it the release build is left unsigned.
 */
val keystorePropsFile: File = File(
    providers.gradleProperty("snapsi.keystoreProperties").orNull
        ?: providers.environmentVariable("SNAPSI_KEYSTORE_PROPERTIES").orNull
        ?: File(System.getProperty("user.home"), "SnapsiKeys/keystore.properties").path,
)
val keystoreProps: Properties = Properties().also { p ->
    if (keystorePropsFile.isFile) keystorePropsFile.inputStream().use { input -> p.load(input) }
}
val hasReleaseKey: Boolean = keystoreProps.getProperty("storeFile")?.let { path -> File(path).isFile } ?: false

android {
    namespace = "com.snapsi.booth"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.snapsi.booth"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        buildConfigField("long", "BUILD_TIME", "${System.currentTimeMillis()}L")
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = File(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Snapsi 1.0.0: R8 + resource shrinking; the Baseline Profile (src/release/generated/baselineProfiles) is
            // merged in by the baselineprofile plugin. Test mode defaults OFF (BuildConfig.DEBUG = false).
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseKey) signingConfig = signingConfigs.getByName("release")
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
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        // V1 screenshot tests: Robolectric cannot open its SDK jar when the Maven folder path has a space
        // (Windows user folders like "C:\Users\First Last"); use the folder's space-free 8.3 short name instead.
        val m2 = File(System.getProperty("user.home"), ".m2")
        if (m2.path.contains(' ') && System.getProperty("os.name").startsWith("Windows") && m2.isDirectory) {
            val short = providers.exec {
                commandLine("cmd", "/c", "for %I in (\"${m2.path}\") do @echo %~sI")
                isIgnoreExitValue = true
            }.standardOutput.asText.get().trim()
            if (short.isNotEmpty() && !short.contains(' ')) {
                unitTests.all { it.systemProperty("maven.repo.local", "$short/repository") }
            }
        }
    }
}


dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.zxing.core)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.profileinstaller)
    "baselineProfile"(project(":baselineprofile"))
    // JankStats frame logging in debug builds only (com.snapsi.booth.debug.JankLogger).
    debugImplementation(libs.androidx.metrics.performance)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // V1 screenshot tests (Robolectric native graphics → docs/design-check/).
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

baselineProfile {
    // Profiles are generated on demand (gradlew :app:generateBaselineProfile with a device), not on every build.
    automaticGenerationDuringBuild = false
    dexLayoutOptimization = true
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
