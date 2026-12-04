// Cihazio iPhone: Android uygulamasının kaynaklarını Kotlin/Native ile derler (Compose Multiplatform)
pluginManagement { repositories { gradlePluginPortal(); mavenCentral(); google() } }
dependencyResolutionManagement { repositories { mavenCentral(); google() } }
rootProject.name = "cihazio-ios"
include(":uygulama")
