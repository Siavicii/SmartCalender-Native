pluginManagement {
    repositories {
        maven { url = uri("/home/hatch/workspace/native-apk-build/local-maven") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("/home/hatch/workspace/native-apk-build/local-maven") }
        google()
        mavenCentral()
    }
}
rootProject.name = "SmartCal"
include(":app")
