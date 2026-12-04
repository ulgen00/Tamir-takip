// Uygulamanın bütün kodu (Android kaynakları + iPhone karşılıkları). Xcode'a açılan çerçeve (CihazioKit) üst klasörde:
// orada yalnızca ana ekran Objective-C'ye açılır, buradaki yüzlerce sınıf açılmaz (ad çakışması derlemeyi bozmasın).
plugins {
    kotlin("multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

// Android kaynakları derlemeden önce kopyalanır; yalnızca Dispatchers.IO iPhone'daki karşılığıyla değiştirilir
// (iPhone'da Dispatchers.IO ayrı bir uzantı olarak gelir; Android dosyaları değişmesin diye kopyada düzeltilir)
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
    filter { it.replace(Regex("""(kotlinx\.coroutines\.)?\bDispatchers\.IO\b"""), "com.cepatolyesi.app.IosDispatchers.IO") }
}
tasks.matching { it.name.startsWith("compileKotlinIos") || it.name.startsWith("compileIos") }.configureEach { dependsOn(kaynakKopyala) }

kotlin {
    iosArm64(); iosSimulatorArm64()
    sourceSets {
        val iosMain by creating {
            dependsOn(commonMain.get())
            // Android uygulamasının ortak dosyaları; Android'e özgü olanların iOS karşılığı src/iosMain/kotlin'de
            kotlin.srcDir(androidKopya)
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation(compose.ui)
                implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
                implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
            }
        }
        listOf("iosArm64Main", "iosSimulatorArm64Main").forEach { getByName(it).dependsOn(iosMain) }
    }
}
