plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.smartcal.app"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.smartcal.app.nativeproto"
        minSdk = 24
        targetSdk = 35
        versionCode = 8
        versionName = "2.0.3"
    }

    signingConfigs {
        create("release") {
            val ksFile = file("smartcal-release.jks")
            if (ksFile.exists() &&
                !System.getenv("KEYSTORE_PASSWORD").isNullOrBlank() &&
                !System.getenv("KEY_ALIAS").isNullOrBlank() &&
                !System.getenv("KEY_PASSWORD").isNullOrBlank()
            ) {
                storeFile = ksFile
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildFeatures {
        viewBinding = false
        buildConfig = true
        compose = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            val ksFile = file("smartcal-release.jks")
            val hasReleaseSigning = ksFile.exists() &&
                !System.getenv("KEYSTORE_PASSWORD").isNullOrBlank() &&
                !System.getenv("KEY_ALIAS").isNullOrBlank() &&
                !System.getenv("KEY_PASSWORD").isNullOrBlank()
            // No debug fallback for a real release build: assembling or
            // bundling the release APK without the release keystore/secrets
            // FAILS instead of silently shipping a DEBUG-signed APK.
            // Register KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS and
            // KEY_PASSWORD in GitHub Actions secrets (CI decodes the
            // keystore to app/smartcal-release.jks). Lint/unit-test runs,
            // which produce no APK and run without the secrets in CI, only
            // configure the variant and are not blocked.
            val assemblingRelease = gradle.startParameter.taskNames.any { task ->
                val name = task.substringAfterLast(':').lowercase()
                name.contains("assemblerelease") ||
                    name.contains("bundlerelease") ||
                    name.contains("packagerelease") ||
                    name == "assemble" || name == "bundle" || name == "build"
            }
            if (!hasReleaseSigning && assemblingRelease) {
                throw GradleException(
                    "SmartCal: release signing secrets missing " +
                        "(app/smartcal-release.jks + KEYSTORE_PASSWORD + KEY_ALIAS + KEY_PASSWORD). " +
                        "Refusing to build a DEBUG-signed release APK."
                )
            }
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    lint {
        checkReleaseBuilds = true
        abortOnError = false // TEMP-DIAGNOSTIC
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    applicationVariants.all {
        val variant = this
        variant.outputs
            .map { it as com.android.build.gradle.internal.api.BaseVariantOutputImpl }
            .forEach { output ->
                output.outputFileName = "SmartCal-Native-v${variant.versionName}.apk"
            }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
