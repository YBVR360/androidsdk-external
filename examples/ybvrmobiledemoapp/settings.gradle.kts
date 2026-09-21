pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // The YBVR SDK and its patched ExoPlayer build, shipped in this repo.
        maven { url = uri("${rootDir}/../../maven") }
        google()
        mavenCentral()
    }
}
rootProject.name = "ybvrmobiledemoapp"
include(":app")
