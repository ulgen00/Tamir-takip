plugins { kotlin("jvm") version "2.1.0" }
kotlin { jvmToolchain(21) }

// iPhone karşılıkları paket adı değiştirilerek JVM'de derlenir (java.* paketleri JVM'de yasak)
val gen = layout.buildDirectory.dir("uyum-kopya")
val kopya by tasks.registering(Sync::class) {
    from("../uygulama/src/iosMain/kotlin/uyum") { include("OrgJson.kt", "JavaTime.kt", "JavaTimeExtra.kt", "JavaTimeTemporal.kt", "JavaUtil.kt", "JavaText.kt", "Zxing*.kt") }
    into(gen)
    filter { it.replace("package org.json", "package esdeger.json").replace(Regex("""(?<![\w.])java\.(time|util|text|io|net|lang)\b"""), "esdeger.java.$1").replace("com.google.zxing", "esdeger.zxing") }
}
// ZIP yazıcı JVM'in kendi java.io'su ile derlenir (yalnızca paket adı değişir), çıktısı Java'nın ZIP okuyucusuyla denetlenir
val zipGen = layout.buildDirectory.dir("uyum-zip")
val zipKopya by tasks.registering(Sync::class) {
    from("../uygulama/src/iosMain/kotlin/uyum") { include("JavaZip.kt", "ZipOku.kt") }
    // Web panelinin saf Kotlin deflate açıcısı (tarayıcıda zlib yok)
    from("../../web/src/wasmJsMain/kotlin/uyum") { include("Inflate.kt") }
    into(zipGen)
    filter { it.replace("package java.util.zip", "package esdeger.zip") }
}
sourceSets["main"].kotlin.srcDir(gen)
sourceSets["main"].kotlin.srcDir(zipGen)
tasks.named("compileKotlin") { dependsOn(kopya, zipKopya) }

// Android'in gerçek org.json'u (Robolectric'in Android kütüphanesinden)
val androidAll = fileTree(System.getProperty("user.home") + "/.m2/repository/org/robolectric/android-all-instrumented") { include("**/android-all-instrumented-14-*.jar") }
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
    testImplementation(androidAll)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") { isTransitive = false }
    testImplementation("com.google.zxing:core:3.5.3")
    testImplementation("com.google.zxing:javase:3.5.3")
}
tasks.test { testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } }
