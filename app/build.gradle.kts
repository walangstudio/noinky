plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "studio.walang.noinky"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.cydeswype.inktap"
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        versionName = "0.3.0"
    }

    // Release signing comes from the environment (CI secrets); without it, assembleRelease stays unsigned.
    val keystore = System.getenv("INKTAP_KEYSTORE")
    signingConfigs {
        if (keystore != null) create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("INKTAP_KEYSTORE_PASSWORD")
            keyAlias = "upload"
            keyPassword = System.getenv("INKTAP_KEYSTORE_PASSWORD")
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
