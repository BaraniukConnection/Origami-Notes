// VDS: Typer — the note editor's rich-text engine.
// A vendored copy of compose-rich-editor, owned here so its bugs can be fixed in place. See NOTICE.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    // Upstream package kept as-is: the app's imports stay unchanged and upstream fixes still diff cleanly.
    namespace = "com.mohamedrejeb.richeditor"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        compose = true
    }
    // The engine reads SystemClock; plain JVM tests get a harmless default for it.
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)

    // HTML tokenizer and entity codec the HTML parser is built on.
    implementation(libs.ksoup.html)
    implementation(libs.ksoup.entities)

    testImplementation(libs.junit)
}
