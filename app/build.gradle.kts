plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.oled.widgetmask"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.oled.widgetmask"
        minSdk = 26
        targetSdk = 34
        versionCode = 10
        versionName = "1.7-bind-fix"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // Pin the debug signing key so CI builds can update over each other.
    // On GitHub runners the SDK keystore at ANDROID_HOME/.android/debug.keystore
    // is stable; AGP's implicit default is not. Local builds without it keep
    // Android's normal auto-generated debug key.
    signingConfigs {
        val sdkDebugKeystore = File(
            System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT") ?: "",
            ".android/debug.keystore"
        )
        if (sdkDebugKeystore.isFile) {
            getByName("debug") {
                storeFile = sdkDebugKeystore
                storeType = "PKCS12"
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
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
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.2.1")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.lifecycle:lifecycle-service:2.8.4")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
