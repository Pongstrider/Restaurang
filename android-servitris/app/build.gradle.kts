plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.demo1"
    compileSdk = 35

    defaultConfig {
        val configuredApiUrl = providers.gradleProperty("restaurantApiUrl").orNull
        val apiUrl = configuredApiUrl ?: "http://10.0.2.2:8080/restaurang/api/"
        val escapedApiUrl = apiUrl.replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "RESTAURANT_API_URL", "\"$escapedApiUrl\"")
        buildConfigField("boolean", "RESTAURANT_API_URL_CONFIGURED", "${configuredApiUrl != null}")
        applicationId = "com.example.demo1"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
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
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    implementation("com.squareup.retrofit2:retrofit:3.0.0")
    implementation("com.squareup.retrofit2:converter-gson:3.0.0")
}
