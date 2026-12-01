// Top-level build file. Versions live in gradle/libs.versions.toml.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    // Kotlin 2 ships the Compose compiler as a Kotlin plugin, versioned with Kotlin itself.
    alias(libs.plugins.kotlin.compose) apply false
}
