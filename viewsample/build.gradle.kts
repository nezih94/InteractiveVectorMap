plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.nezihyilmaz.interactivevectormap.sample.view"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nezihyilmaz.interactivevectormap.sample.view"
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
}

dependencies {
    implementation(project(":map-sdk-view"))
    implementation(project(":map-data-world"))
    implementation(project(":map-data-world2"))
    implementation(project(":map-data-europe"))
    implementation(project(":map-data-africa"))
    implementation(project(":map-data-russia"))
    implementation(project(":map-data-uk"))
    implementation(project(":map-data-usa"))
    implementation(project(":map-data-turkey"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
}
