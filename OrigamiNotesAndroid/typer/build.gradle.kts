// VDS: Typer — the note editor's rich-text engine.
// A vendored copy of compose-rich-editor, owned here so its bugs can be fixed in place. See NOTICE.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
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
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    // HTML tokenizer and entity codec the HTML parser is built on.
    implementation("com.mohamedrejeb.ksoup:ksoup-html:0.4.0")
    implementation("com.mohamedrejeb.ksoup:ksoup-entities:0.4.0")

    testImplementation("junit:junit:4.13.2")
}
