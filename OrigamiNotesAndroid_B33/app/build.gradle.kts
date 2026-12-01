import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// One signing key for every build, kept outside the repository: local.properties says where
// (oxygen.keystore=…). An update installs over the app only when it is signed with the same key, so
// Studio, the terminal and the release must all use this one. Without it the build falls back to
// the machine's own debug key, so anyone can still build the project.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val oxygenKeystore = localProperties.getProperty("oxygen.keystore")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "com.origaminotes.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.origaminotes.app"
        minSdk = 26
        targetSdk = 34
        // The release number: B21 → 21, so every release is a higher code than the last.
        versionCode = 21
        versionName = "B21 [Organise]"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (oxygenKeystore != null) {
            create("oxygen") {
                storeFile = oxygenKeystore
                storePassword = localProperties.getProperty("oxygen.storePassword", "android")
                keyAlias = localProperties.getProperty("oxygen.keyAlias", "androiddebugkey")
                keyPassword = localProperties.getProperty("oxygen.keyPassword", "android")
            }
        }
    }

    buildTypes {
        val oxygen = signingConfigs.findByName("oxygen")
        debug {
            if (oxygen != null) signingConfig = oxygen
        }
        release {
            signingConfig = oxygen ?: signingConfigs.getByName("debug")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // BUILD-OxNotes: the test build of the BUILD_OxNotes branch. Its own application id puts
        // it next to the main app instead of over it, so trying an update never touches the notes
        // in the real one. Name and icon come from src/buildOxNotes/res.
        create("buildOxNotes") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".build"
            versionNameSuffix = "-BUILD"
            matchingFallbacks += "debug"
        }
    }

    // ponytail: old variant API, gone in AGP 9 — move to androidComponents.onVariants then.
    applicationVariants.all {
        if (buildType.name == "buildOxNotes") {
            outputs.all {
                (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl)
                    .outputFileName = "BUILD-OxNotes.apk"
            }
        }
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
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Notes, folders, settings and every rule about them. No UI in there.
    implementation(project(":core"))

    // Rich text editing in the note editor (bold/italic/colors/links, HTML round-trip).
    // VDS: Typer, our own copy of compose-rich-editor — see typer/NOTICE.
    implementation(project(":typer"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    // Vision DesignSystem 2 glass: what floats over content blurs the content behind it.
    implementation(libs.haze)

    // Home screen widgets, written in a Compose-style API. Each widget keeps what it was
    // pointed at in a preferences store of its own, hence DataStore here.
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.datastore.preferences)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
}
