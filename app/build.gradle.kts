plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.jichuk.widget"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jichuk.widget"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0"
    }
    // 항상 같은 서명 → 앞으로는 지우지 않고 바로 업데이트
    signingConfigs {
        create("fixed") {
            storeFile = file("jichuk.keystore")
            storePassword = "jichuk123"
            keyAlias = "jichuk"
            keyPassword = "jichuk123"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("fixed") }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixed")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
