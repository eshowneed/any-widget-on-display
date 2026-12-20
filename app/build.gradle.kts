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
        versionCode = 14
        versionName = "1.9-fixes"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // CI writes a known-good PKCS#12 debug keystore and points CI_DEBUG_KEYSTORE at it.
    // Pinning it explicitly stops AGP from generating a fresh debug key on every run.
    // Local builds without CI_DEBUG_KEYSTORE keep Android's normal auto-generated key.
    signingConfigs {
        val ciKeystorePath = System.getenv("CI_DEBUG_KEYSTORE")
        if (!ciKeystorePath.isNullOrBlank()) {
            val ciKeystore = File(ciKeystorePath)
            if (ciKeystore.isFile) {
                getByName("debug") {
                    storeFile = ciKeystore
                    storeType = "PKCS12"
                    storePassword = "android"
                    keyAlias = "androiddebugkey"
                    keyPassword = "android"
                }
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
        versionCode = 13
        versionName = "1.9-redesign"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // CI writes a known-good PKCS#12 debug keystore and points CI_DEBUG_KEYSTORE at it.
    // Pinning it explicitly stops AGP from generating a fresh debug key on every run.
    // Local builds without CI_DEBUG_KEYSTORE keep Android's normal auto-generated key.
    signingConfigs {
        val ciKeystorePath = System.getenv("CI_DEBUG_KEYSTORE")
        if (!ciKeystorePath.isNullOrBlank()) {
            val ciKeystore = File(ciKeystorePath)
            if (ciKeystore.isFile) {
                getByName("debug") {
                    storeFile = ciKeystore
                    storeType = "PKCS12"
                    storePassword = "android"
                    keyAlias = "androiddebugkey"
                    keyPassword = "android"
                }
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
