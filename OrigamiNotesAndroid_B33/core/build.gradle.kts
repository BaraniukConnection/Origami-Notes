// :core — what a note is and where it lives: the model, the rules over it, Room and settings.
// No Compose and no screens, so a change to the UI never recompiles (or re-runs kapt over) this.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    id("kotlin-kapt") // For Room; ships inside the Kotlin plugin, so it has no version of its own
}

android {
    namespace = "com.origaminotes.core"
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
}

dependencies {
    implementation(libs.androidx.core.ktx)

    // Entity decoding for the one-off stored-HTML repair (StoredHtmlRepair). Pure Kotlin.
    implementation(libs.ksoup.entities)

    // Settings persistence
    implementation(libs.androidx.datastore.preferences)

    // Room. `api`: the entities carry its annotations, and its coroutines come along for the Flows.
    api(libs.androidx.room.runtime)
    api(libs.androidx.room.ktx)
    kapt(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    // Android ships org.json; plain JVM tests need the real thing.
    testImplementation(libs.json)
}
