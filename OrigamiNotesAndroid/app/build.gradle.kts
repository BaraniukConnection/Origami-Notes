import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("kotlin-kapt") // For Room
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
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.6")

    // DataStore for settings persistence
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Rich text editing in the note editor (bold/italic/colors/links, HTML round-trip).
    // VDS: Typer, our own copy of compose-rich-editor — see typer/NOTICE.
    implementation(project(":typer"))

    // Home screen widgets, written in a Compose-style API
    implementation("androidx.glance:glance-appwidget:1.1.0")
    implementation("androidx.glance:glance-material3:1.1.0")

    // Room Database
    val room_version = "2.6.1"
    implementation("androidx.room:room-runtime:$room_version")
    implementation("androidx.room:room-ktx:$room_version") // For coroutines
    kapt("androidx.room:room-compiler:$room_version")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
