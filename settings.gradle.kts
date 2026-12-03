pluginManagement {
    val local = java.util.Properties().apply {
        val propertiesFile = file("local.properties")
        if (propertiesFile.exists()) propertiesFile.inputStream().use(::load)
    }
    val flutterSdkPath = local.getProperty("flutter.sdk")
        ?: System.getenv("FLUTTER_ROOT")
        ?: error("Set flutter.sdk in local.properties or FLUTTER_ROOT")
    includeBuild("$flutterSdkPath/packages/flutter_tools/gradle")
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_PROJECT)
    repositories { google(); mavenCentral() }
}

rootProject.name = "ServeEasyOps"
include(":app")

apply(from = file("flutter_catalogue/.android/include_flutter.groovy"))
