import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val signingProperties = Properties().apply {
    val propertiesFile = rootProject.file("keystore/keystore.properties")
    if (propertiesFile.isFile) propertiesFile.inputStream().use(::load)
}

android {
    namespace = "com.slimenull.customsidebuttonfunctions"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.arena.sidekeylab"
        minSdk = 26
        targetSdk = 35
        versionCode = 20
        versionName = "0.7.4"
        // Lint's translation model still reads this list rather than localeFilters.
        resourceConfigurations += listOf("en", "zh")
    }

    signingConfigs {
        create("release") {
            // Release secrets may be supplied through the environment and must
            // never be stored in source, backups, or release attachments.
            val storePath = System.getenv("KEYLAB_STORE_FILE") ?: signingProperties.getProperty("storeFile")
            if (!storePath.isNullOrBlank()) {
                storeFile = rootProject.file(storePath)
                storePassword = System.getenv("KEYLAB_STORE_PASSWORD") ?: signingProperties.getProperty("storePassword")
                keyAlias = System.getenv("KEYLAB_KEY_ALIAS") ?: signingProperties.getProperty("keyAlias")
                keyPassword = System.getenv("KEYLAB_KEY_PASSWORD") ?: signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(project(":kit"))
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kyant.backdrop)
    implementation(libs.kyant.shapes)
    implementation(libs.miuix.blur)
    implementation(libs.materialkolor.utilities)
    implementation(libs.aboutlibraries.core)
    implementation(libs.androidx.profileinstaller)
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.4")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.runtime:runtime:1.8.0")
    implementation("androidx.compose.ui:ui:1.8.0")
    implementation("androidx.compose.ui:ui-tooling-preview:1.8.0")
    implementation("androidx.compose.foundation:foundation:1.8.0")
    implementation("androidx.compose.material:material-icons-extended-android:1.7.8")
    implementation(libs.compose.material3)
    debugImplementation("androidx.compose.ui:ui-tooling:1.8.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")

    // Xposed/LSPosed supplies these classes at runtime; they must not be packaged in the APK.
    compileOnly("io.github.libxposed:api:102.0.0")
    implementation("io.github.libxposed:service:102.0.0")

    // Shizuku is used from the application process before falling back to the existing su path.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
