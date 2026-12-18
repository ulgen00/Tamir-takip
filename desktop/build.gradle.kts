plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
}

val androidSrc = "../android/app/src/main/java/com/cepatolyesi/app"

kotlin {
    jvmToolchain(21)
    sourceSets["main"].kotlin.apply {
        // Android uygulamasının ortak dosyaları aynen derlenir; Android'e özgü olanların masaüstü karşılığı src/main/kotlin'de
        srcDir("../android/app/src/main/java")
        exclude(
            "com/cepatolyesi/app/MainActivity.kt",
            "com/cepatolyesi/app/ui/Scanner.kt",
            "com/cepatolyesi/app/ui/IdScan.kt",
            "com/cepatolyesi/app/ui/Contacts.kt",
            "com/cepatolyesi/app/AppIcons.kt",
            "com/cepatolyesi/app/ui/PhotoStrip.kt",
            "com/cepatolyesi/app/ui/PlatformDialog.kt",
            "com/cepatolyesi/app/ReceiptPrint.kt",
        )
    }
}
// IMEI -> marka/model veritabanı (depodaki tac/) uygulamanın içine "tac/" olarak konur
val tacRes = layout.buildDirectory.dir("tacRes")
val copyTac by tasks.registering(Sync::class) { from("../tac"); into(tacRes.map { it.dir("tac") }) }
sourceSets["main"].resources.srcDir(tacRes)
tasks.named("processResources") { dependsOn(copyTac) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.json:json:20240303")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.zxing:javase:3.5.3")
    testImplementation(compose.desktop.uiTestJUnit4)
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    // Testler bilgisayarda gerçek pencere açmadan çalışır; veriler geçici klasöre
    systemProperty("cihazio.veri", layout.buildDirectory.dir("test-veri").get().asFile.path)
    systemProperty("cep.girisSiz", "0")
    workingDir = projectDir
    forkEvery = 1   // her test sınıfı ayrı JVM: bellekteki ayarlar sınıflar arasında taşınmasın
}

// Mac paketi: Apple Silicon ve Intel için Compose çizim kütüphaneleri (Linux'ta derlenip .app olarak paketlenir, paketle-mac.sh)
val macRuntime by configurations.creating {
    extendsFrom(configurations.runtimeClasspath.get())
    isCanBeResolved = true; isCanBeConsumed = false
    attributes { configurations.runtimeClasspath.get().attributes.let { src -> src.keySet().forEach { @Suppress("UNCHECKED_CAST") attribute(it as Attribute<Any>, src.getAttribute(it)!!) } } }
}
dependencies {
    macRuntime(compose.desktop.macos_arm64)
    macRuntime(compose.desktop.macos_x64)
}
val macJars by tasks.registering(Sync::class) {
    from(tasks.jar)
    from(macRuntime) { exclude("*linux*", "*windows*") }
    into(layout.buildDirectory.dir("mac-jars"))
}

// Windows paketi (x64): paketle-windows.sh
val winRuntime by configurations.creating {
    extendsFrom(configurations.runtimeClasspath.get())
    isCanBeResolved = true; isCanBeConsumed = false
    attributes { configurations.runtimeClasspath.get().attributes.let { src -> src.keySet().forEach { @Suppress("UNCHECKED_CAST") attribute(it as Attribute<Any>, src.getAttribute(it)!!) } } }
}
dependencies { winRuntime(compose.desktop.windows_x64) }
val winJars by tasks.registering(Sync::class) {
    from(tasks.jar)
    from(winRuntime) { exclude("*linux*", "*macos*") }
    into(layout.buildDirectory.dir("win-jars"))
}

compose.desktop {
    application {
        mainClass = "com.cepatolyesi.app.DesktopMainKt"
    }
}
