plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.kilokoi.notifyenhance"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.kilokoi.notifyenhance"
        minSdk = 35
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        // The release keystore is deliberately NOT committed (see .gitignore) — a private
        // signing key must never live in a public repo. When it is absent, fall back to
        // the debug key so a fresh clone still builds an installable APK.
        if (file("notifyenhance.jks").exists()) {
            create("release") {
                storeFile = file("notifyenhance.jks")
                storePassword = "notifyenhance"
                keyAlias = "notifyenhance"
                keyPassword = "notifyenhance"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += setOf("META-INF/*.version", "META-INF/*.kotlin_module")
        }
    }
}

dependencies {
    // Modern Xposed API (LSPosed). Provided by the framework at runtime; never bundled.
    compileOnly("io.github.libxposed:api:102.0.0")

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.core.ktx)

    implementation(libs.miuix.core)
    implementation(libs.miuix.ui)
    implementation(libs.miuix.material)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.preference)
}
