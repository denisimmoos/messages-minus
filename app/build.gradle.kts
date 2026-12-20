// The version is the two plain lines versionCode/versionName in defaultConfig.
// F-Droid reads them as written, so they stay literal values. Raise both to
// release; the code follows from the name and always goes up:
// (major*10000 + minor*100 + patch)*100 + stage, stage = 10+n alpha,
// 30+n beta, 50+n rc (n = number after the label, 0..19), 90 final.
// 1.1.0-beta -> 1010030, 1.2.0 -> 1020090. Even minor = stable on main,
// odd minor = pre-release on development (.agents/skills/branches).
// The release workflow passes -PappVersion=<name>; it must match versionName.
fun versionCodeFor(name: String): Int {
    val m = Regex("""^(\d+)\.(\d+)\.(\d+)(?:-([A-Za-z]+)\.?(\d*))?$""").matchEntire(name)
        ?: throw GradleException("Version must look like 1.2.3, 1.2.3-beta or 1.2.3-rc2, got: $name")
    val (major, minor, patch) = m.destructured.toList().take(3).map { it.toInt() }
    if (minor > 99 || patch > 99) throw GradleException("Minor and patch must be 0 to 99: $name")
    val label = m.groupValues[4].lowercase()
    val stage = if (label.isEmpty()) 90 else {
        val base = mapOf("alpha" to 10, "beta" to 30, "rc" to 50)[label]
            ?: throw GradleException("Label must be alpha, beta or rc: $name")
        val n = m.groupValues[5].ifEmpty { "0" }.toInt()
        if (n > 19) throw GradleException("The number after the label must be 0 to 19: $name")
        base + n
    }
    return (major * 10000 + minor * 100 + patch) * 100 + stage
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Short hash of the commit a build comes from; "nogit" outside a checkout.
val buildCommit: String = runCatching {
    providers.exec {
        commandLine("git", "rev-parse", "--short=7", "HEAD")
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim()
}.getOrDefault("").ifEmpty { "nogit" }

android {
    namespace = "com.redpantyhose.messages_minus"
    compileSdk = 37
    compileSdkMinor = 2

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // Compressed dex roughly halves the download; installed size is
    // about the same because the phone compiles the code anyway.
    packaging {
        dex.useLegacyPackaging = true
    }

    defaultConfig {
        // The launcher name; the debug build swaps it for "Messages⁻ Debug".
        manifestPlaceholders["appLabel"] = "@string/app_name"
        // Only the app's own languages: libraries bring ~97, which only
        // grow resources.arsc. Keep in step with the values-<lang> folders.
        androidResources.localeFilters += listOf(
            "en", "ar", "de", "es", "fa", "fr", "hi", "ja", "ko", "pl",
            "pt-rBR", "ru", "zh-rCN", "zh-rTW"
        )
        applicationId = "com.redpantyhose.messages_minus"
        minSdk = 29
        targetSdk = 36
        versionCode = 90030
        versionName = "0.9.0-beta"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val name = defaultConfig.versionName!!
    val expected = versionCodeFor(name)
    if (defaultConfig.versionCode != expected) {
        throw GradleException("versionCode for $name must be $expected, not ${defaultConfig.versionCode}")
    }
    (findProperty("appVersion") as String?)?.removePrefix("v")?.let {
        if (it != name) throw GradleException("Tag version $it does not match versionName $name")
    }

    // RELEASE_KEYSTORE lets a throwaway key stand in for a side build without
    // swapping the real release.keystore out of the way.
    val releaseKeystore = file(System.getenv("RELEASE_KEYSTORE") ?: "${rootProject.projectDir}/release.keystore")

    signingConfigs {
        create("sharedDebug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            val ksFile = releaseKeystore
            if (ksFile.exists()) {
                val storePass = System.getenv("KEYSTORE_PASSWORD")
                val keyPass = System.getenv("KEY_PASSWORD")
                if (storePass != null && keyPass != null) {
                    storeFile = ksFile
                    storePassword = storePass
                    keyAlias = System.getenv("KEY_ALIAS") ?: "messages"
                    keyPassword = keyPass
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val ksFile = releaseKeystore
            signingConfig = if (ksFile.exists() &&
                System.getenv("KEYSTORE_PASSWORD") != null &&
                System.getenv("KEY_PASSWORD") != null
            ) {
                signingConfigs.getByName("release")
            } else {
                null
            }
        }
        // A small, shrunk APK for sideloading and testing: R8 like release,
        // but signed with the debug key so it installs over a debug build.
        // A debug build installs next to the real app (own app id, orange
        // icon, "Messages⁻ Debug") like mighty-calendar-alarms' debug builds.
        // It is signed with the committed app/debug.keystore (standard
        // android/androiddebugkey passwords, not secret), so every debug
        // build from any machine installs over the last one.
        getByName("debug") {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug-$buildCommit"
            manifestPlaceholders["appLabel"] = "@string/app_label_debug"
            signingConfig = signingConfigs.getByName("sharedDebug")
        }
        create("sideload") {
            initWith(getByName("debug"))
            applicationIdSuffix = null
            manifestPlaceholders["appLabel"] = "@string/app_name"
            // The commit goes into the version, like mighty-calendar-alarms'
            // debug builds: About then shows which commit is on the phone.
            versionNameSuffix = "-sideload-$buildCommit"
            // A fixed key (-PsideloadKeystore=path) lets each new build update
            // the last one; without it the machine's debug key is used.
            (findProperty("sideloadKeystore") as String?)?.let { path ->
                signingConfig = signingConfigs.create("sideloadKey") {
                    storeFile = file(path)
                    storePassword = findProperty("sideloadStorePassword") as String? ?: "sideload"
                    keyAlias = findProperty("sideloadKeyAlias") as String? ?: "sideload"
                    keyPassword = findProperty("sideloadKeyPassword") as String? ?: "sideload"
                }
            }
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            matchingFallbacks += listOf("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        // android.util.Log and friends throw in local unit tests, which makes
        // any code that only logs a problem untestable. Returning defaults keeps
        // the logging (which is how import problems get diagnosed on a device)
        // without needing a Robolectric runner for pure-logic tests.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":mms"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.window.size)
    implementation(libs.androidx.material.icons.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.libphone)
    implementation(libs.coil.compose)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.glance.preview)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    // L11 deferred wiring: libs.androidx.compose.ui.test.junit4 is catalogued
    // (BOM-managed) but intentionally not wired yet. BOM 2026.11.01 maps it to
    // 1.13.0, which was not in the local Gradle cache at audit time (only
    // 1.12.1 was). Lead must verify online resolution, then add:
    //   androidTestImplementation(platform(libs.androidx.compose.bom))
    //   androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // assembleDebug/testDebugUnitTest do not resolve androidTest configs.

    // Test-only: production still sends through the vendored stack. This is
    // what lets the interop test prove the two stacks read each other's PDUs
    // before the app is switched over to :mms.
    testImplementation(project(":mms"))
    // Real org.json on the unit-test classpath; the android.jar stubs throw.
    testImplementation(libs.org.json)
}

// Fail fast on an unsigned release build locally: signingConfig stays null
// when the keystore/passwords above are absent, and AGP would otherwise
// happily assemble an unsigned APK. Presence checks only - secret values are
// never read here. CI (GitHub Actions sets CI=true) is exempt because the
// release workflow already fails on missing secrets and verifies the APK
// certificate with apksigner after the build.
abstract class VerifyReleaseSigningTask : DefaultTask() {
    @get:org.gradle.api.tasks.Input
    abstract val signingConfigured: org.gradle.api.provider.Property<Boolean>

    @get:org.gradle.api.tasks.Input
    abstract val ciEnvironment: org.gradle.api.provider.Property<Boolean>

    @org.gradle.api.tasks.TaskAction
    fun verify() {
        if (!signingConfigured.get() && !ciEnvironment.get()) {
            throw org.gradle.api.GradleException(
                "Release signing is not configured (no keystore/passwords). " +
                    "Set RELEASE_KEYSTORE, KEYSTORE_PASSWORD and KEY_PASSWORD, " +
                    "or build assembleDebug instead of assembleRelease."
            )
        }
    }
}

val verifyReleaseSigning = tasks.register(
    "verifyReleaseSigning",
    VerifyReleaseSigningTask::class.java
) {
    signingConfigured.set(android.buildTypes.getByName("release").signingConfig != null)
    ciEnvironment.set(System.getenv("CI") != null)
}
tasks.matching { it.name == "assembleRelease" }.configureEach {
    dependsOn(verifyReleaseSigning)
}
