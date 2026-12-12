import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties
import org.gradle.api.tasks.Copy

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Firebase Cloud Messaging needs a google-services.json generated for the
// applicationId. The file is intentionally not committed: CI can provide it as
// a secret, and local builds stay green without it. When present, the Google
// Services plugin wires FirebaseApp and the FCM registration automatically.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Telegram API credentials are never hard-coded. They come from, in order:
//   1. Gradle properties: -Ppealsegram.apiId / -Ppealsegram.apiHash
//   2. Environment variables: PEALSEGRAM_API_ID / PEALSEGRAM_API_HASH or
//      TELEGRAM_API_ID / TELEGRAM_API_HASH (used by GitHub Actions secrets)
//   3. local.properties at the repository root (git-ignored, developer only)
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}

fun telegramCredential(gradleName: String, vararg localNames: String): String? {
    providers.gradleProperty(gradleName).orNull
        ?.trim()?.takeIf(String::isNotEmpty)
        ?.let { return it }
    for (name in localNames) {
        providers.environmentVariable(name).orNull
            ?.trim()?.takeIf(String::isNotEmpty)
            ?.let { return it }
        localProperties.getProperty(name)
            ?.trim()?.takeIf(String::isNotEmpty)
            ?.let { return it }
    }
    return null
}

// --- Native TDLib (libtdjson.so) -------------------------------------------
//
// There is no Maven/JitPack artifact that actually ships TDLib's native JSON
// library: com.github.tdlib:tdlib is not published and the old local-repo stub
// contained only an empty jar. Gradle therefore downloads a pinned, CI-built
// release with real libtdjson.so binaries and unpacks the selected ABIs into a
// generated jniLibs directory that AGP packages into the APK.
//
// Override the cache location or ABI list when needed:
//   ./gradlew assembleDebug -Ppealsegram.abis=arm64-v8a,armeabi-v7a
val tdlibNativesVersion = libs.versions.tdlib.get()
val tdlibNativesUrl = providers.gradleProperty("pealsegram.tdlib.url").getOrElse(
    "https://github.com/up9cloud/android-libtdjson/releases/download/" +
        "v$tdlibNativesVersion/jniLibs.tar.gz"
)
val tdlibNativesArchive = rootProject.layout.projectDirectory
    .dir(".gradle/tdlib-native")
    .file("jniLibs-$tdlibNativesVersion.tar.gz")
val tdlibNativesDir = layout.buildDirectory.dir("generated/tdlib/jniLibs")
val tdlibAbis = providers.gradleProperty("pealsegram.abis")
    .map { value -> value.split(',').map(String::trim).filter(String::isNotEmpty) }
    .getOrElse(listOf("arm64-v8a"))

// The JNI shim is built with CMake unless explicitly disabled.
val nativeEnabled = providers.gradleProperty("pealsegram.native")
    .map(String::toBoolean)
    .getOrElse(true)

val downloadTdlibNatives by tasks.registering {
    group = "tdlib"
    description = "Downloads prebuilt TDLib libtdjson.so binaries."
    inputs.property("url", tdlibNativesUrl)
    outputs.file(tdlibNativesArchive)
    outputs.upToDateWhen {
        tdlibNativesArchive.asFile.exists() && tdlibNativesArchive.asFile.length() > 1_000_000L
    }
    doLast {
        val archive = tdlibNativesArchive.asFile
        archive.parentFile.mkdirs()
        val partial = archive.resolveSibling("${archive.name}.part")
        val connection = URI(tdlibNativesUrl).toURL().openConnection().apply {
            connectTimeout = 30_000
            readTimeout = 180_000
            setRequestProperty("User-Agent", "PealseGram-Gradle")
        }
        connection.getInputStream().use { input ->
            partial.outputStream().use { output -> input.copyTo(output) }
        }
        runCatching {
            Files.move(
                partial.toPath(),
                archive.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        }.onFailure {
            Files.move(partial.toPath(), archive.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}

val extractTdlibNatives by tasks.registering(Copy::class) {
    group = "tdlib"
    description = "Unpacks TDLib libtdjson.so for the selected ABIs."
    dependsOn(downloadTdlibNatives)
    from(tarTree(resources.gzip(tdlibNativesArchive.asFile))) {
        tdlibAbis.forEach { abi -> include("jniLibs/$abi/**") }
        eachFile { path = path.removePrefix("jniLibs/") }
        includeEmptyDirs = false
    }
    into(tdlibNativesDir)
    doLast {
        tdlibAbis.forEach { abi ->
            val library = tdlibNativesDir.get().asFile.resolve("$abi/libtdjson.so")
            check(library.isFile && library.length() > 1_000_000L) {
                "TDLib natives are missing for $abi: ${library.absolutePath}. " +
                    "Check pealsegram.tdlib.url and the selected pealsegram.abis."
            }
        }
    }
}

android {
    namespace = "com.pealsegram.app"
    compileSdk = 35

    // The JNI bridge is compiled with CMake. It is enabled by default so CI and
    // release builds always contain libpealsegram_tdjson.so. Developers without
    // an NDK can pass -Ppealsegram.native=false to compile the Kotlin layer only.
    if (nativeEnabled) {
        ndkVersion = libs.versions.ndk.get()
    }

    defaultConfig {
        applicationId = "com.pealsegram.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        // Optional Telegram API credentials. Never commit real secrets: put
        // them in the git-ignored local.properties or CI secrets instead.
        // They can also be entered at runtime in Settings → Прокси и соединение.
        val apiId = telegramCredential(
            "pealsegram.apiId",
            "PEALSEGRAM_API_ID",
            "TELEGRAM_API_ID"
        )?.toIntOrNull() ?: 0
        val apiHash = telegramCredential(
            "pealsegram.apiHash",
            "PEALSEGRAM_API_HASH",
            "TELEGRAM_API_HASH"
        ).orEmpty()
        buildConfigField("int", "TELEGRAM_API_ID", apiId.toString())
        buildConfigField("String", "TELEGRAM_API_HASH", "\"$apiHash\"")

        ndk {
            // Match the ABIs that Gradle unpacks from the TDLib release.
            abiFilters += tdlibAbis
        }

        if (nativeEnabled) {
            externalNativeBuild {
                cmake {
                    cppFlags += listOf("-std=c++17", "-fexceptions", "-frtti")
                    arguments += listOf("-DANDROID_STL=c++_shared")
                }
            }
        }
    }

    if (nativeEnabled) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = libs.versions.cmake.get()
            }
        }
    }

    signingConfigs {
        // CI produce an installable release artifact without secret material.
        // Replace with a real upload key for store distribution.
        create("ci") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // R8 keeps the APK small while explicit keep rules protect the
            // reflective TDLib bridge, Room, Firebase and Glance entry points.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("ci")
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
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

    sourceSets {
        getByName("main") {
            // libtdjson.so (and any other TDLib natives) come from the
            // downloadTdlibNatives/extractTdlibNatives tasks above.
            jniLibs.srcDir(tdlibNativesDir)
        }
    }

    packaging {
        jniLibs {
            // Extract .so files from the APK at install time. The JNI shim
            // loads libtdjson.so by name with dlopen(), which only resolves
            // reliably when the native library sits on the filesystem.
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

// Make sure the native libraries exist before AGP merges jniLibs and builds
// the APK. Kotlin-only builds (-Ppealsegram.native=false) skip the download.
if (nativeEnabled) {
    tasks.named("preBuild") {
        dependsOn(extractTdlibNatives)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.security.crypto)
    implementation(libs.firebase.messaging)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)

    // TDLib's native libtdjson.so is fetched and packaged by the Gradle tasks
    // at the top of this file; no Maven artifact ships those binaries.

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.espresso.core)
}
