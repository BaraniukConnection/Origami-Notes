// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("com.android.library") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    // Kotlin 2 ships the Compose compiler as a Kotlin plugin, versioned with Kotlin itself.
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
