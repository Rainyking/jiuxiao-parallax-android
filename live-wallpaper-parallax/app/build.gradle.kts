plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    kotlinOptions {
        jvmTarget = "17"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    namespace = "com.example.parallaxwallpaper"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.parallaxwallpaper"
        minSdk = 23
        targetSdk = 35
        versionCode = 6
        versionName = "4.1.0-jiuxiao-17-attacks"
    }

    buildFeatures {
        buildConfig = true
    }
}
