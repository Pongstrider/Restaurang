plugins {
    alias(libs.plugins.android.application)
}

abstract class SetupRestaurantApiTunnelTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val adbExecutable: RegularFileProperty

    @TaskAction
    fun setupTunnelForConnectedDevices() {
        val adb = adbExecutable.get().asFile.absolutePath
        val devicesProcess = ProcessBuilder(adb, "devices")
            .redirectErrorStream(true)
            .start()
        val devicesOutput = devicesProcess.inputStream.bufferedReader().use { it.readText() }
        check(devicesProcess.waitFor() == 0) { "Kunde inte läsa anslutna Android-enheter från ADB." }

        devicesOutput.lineSequence()
            .drop(1)
            .map { it.trim().split(Regex("\\s+")) }
            .filter { it.size >= 2 && it[1] == "device" }
            .forEach { device ->
                val tunnelProcess = ProcessBuilder(
                    adb, "-s", device[0], "reverse", "tcp:8080", "tcp:8080"
                ).redirectErrorStream(true).start()
                val tunnelOutput = tunnelProcess.inputStream.bufferedReader().use { it.readText() }
                check(tunnelProcess.waitFor() == 0) {
                    "Kunde inte skapa Payara-tunnel för ${device[0]}: ${tunnelOutput.trim()}"
                }
                println("Payara-tunnel skapad för Android-enhet ${device[0]}.")
            }
    }
}

android {
    namespace = "com.example.demo1"
    compileSdk = 35

    defaultConfig {
        val configuredApiUrl = providers.gradleProperty("restaurantApiUrl").orNull
        val apiUrl = configuredApiUrl ?: "http://127.0.0.1:8080/restaurang/api/"
        val escapedApiUrl = apiUrl.replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "RESTAURANT_API_URL", "\"$escapedApiUrl\"")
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

val setupRestaurantApiTunnel = tasks.register("setupRestaurantApiTunnel", SetupRestaurantApiTunnelTask::class.java) {
    adbExecutable.set(androidComponents.sdkComponents.adb)
}

tasks.named("preBuild").configure {
    dependsOn(setupRestaurantApiTunnel)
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
