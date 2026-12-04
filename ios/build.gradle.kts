// Cihazio iPhone: Xcode'un kullandığı çerçeve (CihazioKit). Uygulamanın kodu uygulama/ alt projesinde;
// burada yalnızca Swift'in açtığı ana ekran var, böylece Objective-C başlığına (CihazioKit.h) başka bir şey girmez.
plugins {
    kotlin("multiplatform") version "2.1.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.0"
    id("org.jetbrains.compose") version "1.7.3"
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework { baseName = "CihazioKit"; isStatic = true; binaryOption("bundleId", "com.cihazio.app.kit") }
    }
    sourceSets {
        val iosMain by creating {
            dependsOn(commonMain.get())
            dependencies { implementation(project(":uygulama")) }
        }
        listOf("iosArm64Main", "iosSimulatorArm64Main").forEach { getByName(it).dependsOn(iosMain) }
    }
}
