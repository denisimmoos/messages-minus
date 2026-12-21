plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.redpantyhose.messages_minus.mms"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        minSdk = 29
        consumerProguardFiles("consumer-rules.pro")
    }

    // Lint guards one thing: no call to an API newer than Android 10 without
    // a version check, which would crash only on older phones. CI runs it;
    // the other checks are style noise inherited from upstream.
    lint {
        checkOnly += "NewApi"
        abortOnError = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The PDU and SMIL layers are deliberately free of android.* imports so they
    // run under plain JUnit; android.util.Log would otherwise throw in unit
    // tests and force a Robolectric runner on code that needs none.
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}
