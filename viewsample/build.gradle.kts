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
    implementation("com.nezihyilmaz.interactivevectormap:view:1.0.0")
    implementation("com.nezihyilmaz.interactivevectormap:data-world:1.0.0")
    implementation("com.nezihyilmaz.interactivevectormap:data-world2:1.0.0")
    implementation("com.nezihyilmaz.interactivevectormap:data-europe:1.0.0")
    implementation("com.nezihyilmaz.interactivevectormap:data-africa:1.0.0")
    implementation("com.nezihyilmaz.interactivevectormap:data-uk:1.0.0")
    implementation("com.nezihyilmaz.interactivevectormap:data-usa:1.0.0")
    implementation("com.nezihyilmaz.interactivevectormap:data-turkey:1.0.0")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
}
