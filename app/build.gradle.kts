plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The git tag is the single source of truth for the version. The release workflow passes the tag
// (minus its "v") as APP_VERSION; local builds use `git describe`, giving e.g. 0.1.0-3-gabc1234
// between tags, or 0.0.0-dev when there are no tags. Point releases are x.y (0.2) and patches x.y.z
// (0.2.1). versionCode is major*10000 + minor*100 + patch (a point release is patch 0), so keep minor
// and patch under 100; it rises with every release.
fun gitDescribe(): String? = runCatching {
    val p = ProcessBuilder("git", "describe", "--tags", "--match", "v[0-9]*", "--dirty")
        .directory(rootDir).redirectErrorStream(false).start()
    val out = p.inputStream.bufferedReader().readText().trim()
    if (p.waitFor() == 0 && out.isNotEmpty()) out else null
}.getOrNull()

val appVersionName: String = (System.getenv("APP_VERSION") ?: gitDescribe())?.removePrefix("v") ?: "0.0.0-dev"
val appVersionCode: Int = Regex("""^(\d+)\.(\d+)(?:\.(\d+))?""").find(appVersionName)
    ?.destructured?.let { (major, minor, patch) -> major.toInt() * 10000 + minor.toInt() * 100 + (patch.toIntOrNull() ?: 0) }
    ?.coerceAtLeast(1) ?: 1

android {
    namespace = "org.gkt.jazzscales"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.gkt.jazzscales"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
    }
    // Release signing comes from the environment (set by the release workflow from repository
    // secrets). Without it the release build is simply unsigned, so local builds still work.
    val keystorePath = System.getenv("JAZZ_KEYSTORE_FILE")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("JAZZ_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("JAZZ_KEY_ALIAS")
                keyPassword = System.getenv("JAZZ_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    androidResources { noCompress += listOf("pcm", "otf", "json", "ogg") } // ogg: opened by file descriptor for decoding
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(bom)
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // the android.jar org.json is a stub in JVM tests
}
