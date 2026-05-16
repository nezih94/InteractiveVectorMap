plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.nezihyilmaz.interactivevectormap.sample.compose"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nezihyilmaz.interactivevectormap.sample.compose"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":map-sdk-compose"))
    implementation(project(":map-data-world"))
    implementation(project(":map-data-turkey"))
    implementation(project(":map-data-usa"))
    implementation(project(":map-data-uk"))
    implementation(project(":map-data-europe"))
    implementation(project(":map-data-world2"))
    implementation(project(":map-data-africa"))
    implementation(project(":map-data-russia"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose")
}
