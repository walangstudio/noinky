plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "studio.walang.noinky"
    compileSdk = 35

    defaultConfig {
        applicationId = "studio.walang.noinky"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    // Release signing comes from the environment (CI secrets); without it, assembleRelease stays unsigned.
    val keystore = System.getenv("NOINKY_KEYSTORE")
    signingConfigs {
        if (keystore != null) create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("NOINKY_KEYSTORE_PASSWORD")
            keyAlias = "noinky"
            keyPassword = System.getenv("NOINKY_KEYSTORE_PASSWORD")
        }
    }
    buildTypes {
        release { if (keystore != null) signingConfig = signingConfigs.getByName("release") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
