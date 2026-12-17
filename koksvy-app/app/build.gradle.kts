plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "se.antonsskafferi.koksvy"
    compileSdk = 37

    defaultConfig {
        val apiUrl = providers.gradleProperty("restaurantApiUrl")
            .orElse("http://10.0.2.2:8080/restaurang/api/").get()
        val escapedApiUrl = apiUrl.replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "RESTAURANT_API_URL", "\"$escapedApiUrl\"")
        applicationId = "se.antonsskafferi.koksvy"
        minSdk = 26
        targetSdk = 35 // 37 blockerar anrop till lokalt nät (10.0.2.2, 192.168.x) utan tillstånd
        versionCode = 1
        versionName = "1.0"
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
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.livedata)
    implementation(libs.flexbox)

    implementation("com.squareup.retrofit2:retrofit:3.0.0")
    implementation("com.squareup.retrofit2:converter-gson:3.0.0")
}
