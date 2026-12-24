import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.googleServices)
}

android {
    namespace = "com.mehmetbozkurt.clink"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.mehmetbozkurt.clink"
        minSdk = 26
        targetSdk = 37
        versionCode = 10
        versionName = "1.0.0"
        // RevenueCat's public Android SDK key ("goog_…"), from local.properties (git-ignored) as revenuecat.apiKey.
        // Empty when missing: the app then uses the in-memory store and nothing can really be bought.
        val localProps = Properties().apply {
            rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
        }
        buildConfigField("String", "REVENUECAT_API_KEY", "\"${localProps.getProperty("revenuecat.apiKey", "")}\"")
    }
    buildFeatures { buildConfig = true }

    // Debug builds are signed with Clink's own debug key (secrets/, git-ignored), so its SHA-1 registered in Firebase
    // is the same on every machine that has the file. Without the file, the machine's default debug key is used.
    signingConfigs {
        getByName("debug") {
            val clinkDebugKey = rootProject.file("secrets/clink-debug.keystore")
            if (clinkDebugKey.exists()) {
                storeFile = clinkDebugKey
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        // Release builds are signed with the Play upload key; its passwords live in secrets/release-signing.properties
        // (git-ignored). Without that file, release builds come out unsigned.
        val releaseProps = rootProject.file("secrets/release-signing.properties")
        if (releaseProps.exists()) {
            val props = Properties().apply { releaseProps.inputStream().use { load(it) } }
            create("release") {
                storeFile = rootProject.file("secrets/" + props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    // "unlocked": a debug build for Mehmet's own phone with every card open. Clink+ and every theme count as bought (in
    // a fake store), and content/paid.json ships inside it, so it needs nothing from Firestore. Never uploaded to Play.
    // Build with `.\gradlew.bat :androidApp:installUnlocked`.
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.findByName("release")
            // R8 drops the library code the app never uses.
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        create("unlocked") {
            initWith(getByName("debug"))
            matchingFallbacks += listOf("debug")
            versionNameSuffix = "-unlocked"
        }
    }
    sourceSets {
        getByName("unlocked") { assets.directories.add(rootProject.file("content").path) }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.play.app.update.ktx)
}
