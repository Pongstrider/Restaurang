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
    namespace = "se.antonsskafferi.koksvy"
    compileSdk = 37

    defaultConfig {
        val apiUrl = providers.gradleProperty("restaurantApiUrl")
            .orElse("http://127.0.0.1:8080/restaurang/api/").get()
        val escapedApiUrl = apiUrl.replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "RESTAURANT_API_URL", "\"$escapedApiUrl\"")
        applicationId = "se.antonsskafferi.koksvy"
        minSdk = 26
        targetSdk = 37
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

// Samma tunnel som servitrisappen: adb reverse tcp:8080 tcp:8080, så att 127.0.0.1:8080 i
// emulatorn/telefonen går till Payara på datorn. 10.0.2.2 fungerar inte på alla datorer.
val setupRestaurantApiTunnel = tasks.register("setupRestaurantApiTunnel", SetupRestaurantApiTunnelTask::class.java) {
    adbExecutable.set(androidComponents.sdkComponents.adb)
}

tasks.named("preBuild").configure {
    dependsOn(setupRestaurantApiTunnel)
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
