import java.text.SimpleDateFormat
import java.util.Date

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.terralive.wallpapers"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.terralive.wallpapers"
        minSdk = 26
        targetSdk = 36
        versionCode = 130
        versionName = "1.1.0-hd-test"
        buildConfigField("String", "BUILD_DATE", "\"" + SimpleDateFormat("M/d/yyyy").format(Date()) + "\"")
    }
    buildFeatures {
        buildConfig = true
    }
    signingConfigs {
        create("release") {
            val ksPath = System.getenv("TERRA_KEYSTORE")
            if (ksPath != null) {
                storeFile = file(ksPath)
                storePassword = System.getenv("TERRA_KEYSTORE_PASS")
                keyAlias = System.getenv("TERRA_KEY_ALIAS") ?: "terra"
                keyPassword = System.getenv("TERRA_KEYSTORE_PASS")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (System.getenv("TERRA_KEYSTORE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            // test builds next to the Play version: gradle assembleDebug -Phdtest
            if (project.hasProperty("hdtest")) applicationIdSuffix = ".hdtest"
            // sign the debug build with the stable Terra key too, so sideloaded
            // debug APKs upgrade cleanly across CI builds (no signature clashes)
            if (System.getenv("TERRA_KEYSTORE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.google.android.play:review:2.0.2")
}
