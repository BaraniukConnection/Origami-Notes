pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "OrigamiNotes"
// :app — screens, widgets, navigation. :core — notes, folders, settings: no UI.
// :typer — VDS: Typer, the rich-text engine.
include(":app")
include(":core")
include(":typer")
