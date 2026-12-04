// Cihazio web paneli (cihazio.com/panel). Uygulamanın kodu Android kaynaklarından kopyalanır; Java/Android
// karşılıkları iPhone sürümünün uyum dosyalarından (platforma bağlı olmayanlar) ve src/wasmJsMain'deki tarayıcı karşılıklarından gelir.
@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
plugins {
    kotlin("multiplatform") version "2.1.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.0"
    id("org.jetbrains.compose") version "1.7.3"
}

val androidKopya = layout.buildDirectory.dir("android-kaynak")
val kaynakKopyala by tasks.registering(Sync::class) {
    from(rootProject.file("../android/app/src/main/java")) {
        exclude(
            "com/cepatolyesi/app/MainActivity.kt",
            "com/cepatolyesi/app/ui/Scanner.kt",
            "com/cepatolyesi/app/ui/IdScan.kt",
            "com/cepatolyesi/app/ui/Contacts.kt",
            "com/cepatolyesi/app/AppIcons.kt",
            "com/cepatolyesi/app/ui/PhotoStrip.kt",
            "com/cepatolyesi/app/ui/PlatformDialog.kt",
            "com/cepatolyesi/app/ReceiptPrint.kt",
            "com/cepatolyesi/app/ZipRead.kt",
        )
    }
    into(androidKopya)
    // Tarayıcıda tek iş parçacığı var: arka plan işleri de aynı döngüde çalışır
    filter { it.replace(Regex("""(kotlinx\.coroutines\.)?\bDispatchers\.IO\b"""), "kotlinx.coroutines.Dispatchers.Default") }
}

// iPhone sürümünün platformdan bağımsız uyum dosyaları (json, tarih, metin, grafik, QR...)
val uyumKopya = layout.buildDirectory.dir("ortak-uyum")
val uyumKopyala by tasks.registering(Sync::class) {
    from(rootProject.file("../ios/uygulama/src/iosMain/kotlin")) {
        include("uyum/**", "AppIconsIos.kt", "ui/PlatformDialogIos.kt", "ui/PhotoStripIos.kt")
        exclude(
            "uyum/JavaNet.kt", "uyum/JavaIo.kt", "uyum/AndroidContent.kt", "uyum/AndroidOs.kt",
            "uyum/UygulamaYardim.kt", "uyum/JavaConcurrent.kt", "uyum/JavaSecurity.kt",
        )
    }
    into(uyumKopya)
    filter {
        it.replace("platform.Foundation.NSLock()", "com.cepatolyesi.app.WebLock()").replace("IosPickers", "WebPickers").replace("com.cepatolyesi.app.IosApp", "com.cepatolyesi.app.WebApp")
            .replace("@OptIn(kotlin.experimental.ExperimentalObjCRefinement::class)", "")
            .replace("@kotlin.native.HiddenFromObjC", "")
            .replace(Regex("""(kotlinx\.coroutines\.)?\bDispatchers\.IO\b"""), "kotlinx.coroutines.Dispatchers.Default").replace("import kotlinx.coroutines.IO", "")
    }
}
tasks.matching { it.name.startsWith("compileKotlinWasm") || it.name.startsWith("compileWasm") }.configureEach { dependsOn(kaynakKopyala, uyumKopyala) }

kotlin {
    wasmJs {
        moduleName = "cihazio"
        browser { commonWebpackConfig { outputFileName = "cihazio.js" } }
        binaries.executable()
    }
    sourceSets {
        val wasmJsMain by getting {
            kotlin.srcDir(androidKopya)
            kotlin.srcDir(uyumKopya)
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation(compose.ui)
                implementation(compose.components.resources)
                implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
                implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
                implementation("org.jetbrains.kotlinx:kotlinx-browser:0.3")
            }
        }
    }
}
