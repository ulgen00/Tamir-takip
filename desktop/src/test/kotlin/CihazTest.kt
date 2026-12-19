package com.cepatolyesi.app

import com.cepatolyesi.app.cihaz.*
import org.junit.Assert.*
import org.junit.Test

class CihazTest {
    private val info = """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
<key>ProductType</key><string>iPhone14,5</string><key>ProductVersion</key><string>17.5.1</string><key>BuildVersion</key><string>21F90</string>
<key>SerialNumber</key><string>F2LXK0ABCD12</string><key>InternationalMobileEquipmentIdentity</key><string>356789123456789</string>
<key>ActivationState</key><string>Activated</string><key>PasswordProtected</key><true/><key>ModelNumber</key><string>MLPF3</string><key>RegionInfo</key><string>TU/A</string>
</dict></plist>"""
    private val disk = """<plist version="1.0"><dict><key>TotalDiskCapacity</key><integer>128000000000</integer><key>TotalDataAvailable</key><integer>40500000000</integer></dict></plist>"""
    private val ioreg = """<plist version="1.0"><dict><key>IORegistry</key><dict><key>CycleCount</key><integer>412</integer><key>DesignCapacity</key><integer>3227</integer><key>AppleRawMaxCapacity</key><integer>2750</integer><key>Temperature</key><integer>3050</integer></dict></dict></plist>"""
    private val fmip = """<plist version="1.0"><dict><key>IsAssociated</key><true/></dict></plist>"""

    @Test fun iphoneBilgi() {
        val d = IPhone.coz("00008110-001", Plist.parse(info) as Map<*, *>, Plist.parse(disk) as Map<*, *>, null, Plist.parse(ioreg), Plist.parse(fmip) as Map<*, *>)
        assertEquals("iPhone 13", d.model)
        assertEquals("iOS 17.5.1 (21F90)", d.surum)
        assertEquals("128 GB", d.depolama)
        assertEquals(85, d.pilSaglik)        // 2750 / 3227
        assertEquals(412, d.pilDongu)
        assertEquals(true, d.kilit)
        val t = d.test()
        assertEquals("iPhone 13", t.device.removePrefix("Apple "))
        assertTrue(t.items.any { it.k == "kilit" && it.r == "fail" })
        assertTrue(t.items.any { it.k == "pil" && it.r == "ok" && it.n.contains("412") })
        assertTrue(t.note.contains("356789123456789"))
    }

    @Test fun kurtarmaModu() {
        val d = IPhone.kurtarmaCoz("CPID: 0x8110\nECID: 0x1A2B3C\nPRODUCT: iPhone14,5\nMODEL: d17ap\nMODE: Recovery\n")!!
        assertEquals(Cihaz.Durum.KURTARMA, d.durum); assertEquals("iPhone 13", d.model); assertEquals("ecid:0x1A2B3C", d.id)
        assertEquals(Cihaz.Durum.DFU, IPhone.kurtarmaCoz("ECID: 0x1\nPRODUCT: iPhone10,6\nMODE: DFU\n")!!.durum)
        assertNull(IPhone.kurtarmaCoz("ERROR: Unable to connect to device"))
    }

    @Test fun android() {
        val l = Android.listeCoz("List of devices attached\nR58N12ABC    device usb:1-1 product:a52qnsxx model:SM_A525F device:a52q transport_id:1\nZY22 unauthorized usb:1-2 transport_id:2\n\n")
        assertEquals(2, l.size); assertEquals("SM A525F", l[0].model); assertEquals(Cihaz.Durum.YETKISIZ, l[1].durum)
        val props = Android.propsCoz("[ro.product.brand]: [samsung]\n[ro.product.model]: [SM-A525F]\n[ro.product.marketname]: [Galaxy A52]\n[ro.build.version.release]: [14]\n[ro.boot.verifiedbootstate]: [green]")
        val bat = "Current Battery Service state:\n  AC powered: false\n  level: 76\n  health: 2\n  temperature: 312\n  mSavedBatteryAsoc: 91\n"
        val df = "Filesystem     1K-blocks     Used Available Use% Mounted on\n/dev/block/dm-8 110000000 60000000 50000000  55% /data\n"
        val d = Android.coz("R58N12ABC", props, bat, 230, df, 1, listOf("351234567890123"), 128_035_676_160)
        assertEquals("Samsung", d.marka); assertEquals("Galaxy A52", d.model); assertEquals("128 GB", d.depolama)
        assertEquals(91, d.pilSaglik); assertEquals(230, d.pilDongu); assertEquals(76, d.pilSeviye); assertEquals(31.2, d.pilSicaklik!!, 0.01)
        assertEquals(true, d.kilit); assertEquals("351234567890123", d.imei)
        assertEquals("351234567890123", Android.parcelString("Result: Parcel(\n  0x00000000: 00000000 0000000f 00350033 00320031 '........3.5.1.2.'\n  0x00000010: 00340033 00360035 00380037 00300039 '3.4.5.6.7.8.9.0.'\n  0x00000020: 00320031 00000033                   '1.2.3...        ')"))
    }

    @Test fun panic() {
        val head = """{"bug_type":"210","timestamp":"2024-06-01 10:22:33.00 +0300","os_version":"iPhone OS 17.5.1 (21F90)"}"""
        val body = """{"product":"iPhone12,1","panicString":"panic(cpu 4 caller 0xfffffff01): userspace watchdog timeout: no successful checkins from com.apple.thermalmonitord in 180 seconds\nservice: com.apple.thermalmonitord, total successful checkins since load (0 seconds ago): 0\nMissing sensor(s): mic1 \nDebugger message: panic\nKernel Extensions in backtrace: com.apple.driver.AppleH13CamIn AppleANS2 AppleBaseband"}"""
        val k = Panic.coz("panic-full-2024-06-01-102233.0002.ips", head + "\n" + body)
        assertEquals("iPhone 11", k.model)
        assertEquals("Sensör bulunamadı: mic1", k.bulgular.first().baslik)
        assertTrue(k.bulgular.any { it.baslik.startsWith("thermalmonitord") })
        // Sürücü listesindeki kamera/NAND/modem adları bulgu sayılmaz
        assertFalse(k.bulgular.any { it.baslik.contains("Kamera") || it.baslik.contains("NAND") || it.baslik.contains("Modem") })
        assertFalse(k.bulgular.any { it.baslik == "Sensör bulunamadı" })
        val k2 = Panic.coz("x.ips", """{"panicString":"panic(cpu 0 caller 0x1): ANS2 Recoverable Panic - assert failed: [384]:nand0\nDebugger message: x"}""")
        assertEquals("Depolama (NAND) hatası", k2.bulgular.first().baslik)
        val oz = Panic.ozet(listOf(k, k, k2))
        assertEquals(2, oz.first().second)
    }

    @Test fun ceviri() {
        val log = listOf("idevicerestore 1.0.0-git-1e04e19 (libirecovery 1.4.0, libtatsu 1.1.1)", "Found device in Normal mode", "Identified device as d73ap, iPhone15,2",
            "Device Product Version: 27.3", "Variant: Customer Erase Install (IPSW)", "This restore will erase all device data.", "Trying to fetch new SHSH blob",
            "ERROR: Unable to send TSS request", "Unable to get SHSH blobs for this device", "[=========          ]  45.5%", "Waiting for NAND (28)", "Updating gas gauge software (47)", "Restore Finished")
        val t = log.map { Ceviri.cevir(it) }
        assertEquals("Telefon normal modda bulundu", t[1]!!.metin)
        assertTrue(t[2]!!.metin.contains("iPhone 14 Pro"))
        assertEquals(Ceviri.Tur.HATA, t[7]!!.tur)
        assertNull(t[9])
        assertEquals("Depolama (NAND) bekleniyor", t[10]!!.metin)
        assertEquals("Pil göstergesi yazılımı güncelleniyor", t[11]!!.metin)
        assertEquals(Ceviri.Tur.BASARI, t[12]!!.tur)
        assertEquals(Ceviri.Tur.AYRINTI, Ceviri.cevir("some unknown output")!!.tur)
        // Telefondaki ekran görüntüsünde İngilizce kalan satırlar
        val eski = listOf("Done sending Yonkers,SysTopPatch1", "Sending Yonkers TSS request...", "Received Yonkers ticket", "Sending FirmwareResponse data now...",
            "Done sending FirmwareUpdater data", "Unknown operation (85)", "Updating Baseband in progress...", "About to send BasebandData...", "Connecting to BasebandData data port 49165",
            "Sending filesystem now...", "Checking for uncollected logs (82)", "Status: Restore Finished", "Device 00008120-001 has successfully entered restore mode")
        eski.forEach { l -> val t = Ceviri.cevir(l)!!; assertTrue("$l → ${t.metin}", t.tur != Ceviri.Tur.AYRINTI)
            assertFalse("$l → ${t.metin}", Regex("\\b(Done|Sending|Received|Unknown|Updating|About|Connecting|data|now)\\b").containsMatchIn(t.metin)) }
        assertNull(Ceviri.cevir("Yonkers,SysTopPatch1: 45.0%"))
        assertTrue(Ceviri.ilerlemeAdi("Yonkers,SysTopPatch1: 45.0%")!!.startsWith("Yonkers"))
        assertEquals("Sistem dosyaları gönderiliyor", Ceviri.ilerlemeAdi("Uploading filesystem:  45.0%"))
        assertEquals("Sistem dosyaları doğrulanıyor", Ceviri.ilerlemeAdi("Verifying filesystem:  10.0%"))
        for (l in listOf("ERROR: Unable to parse TSS response", "ERROR: Unable to find required ApNonce in parameters", "ERROR: Unable to find restore manifest", "ERROR: Something odd happened",
                "Sending proxy payload failed: -1. Sent 0 of 10 bytes.")) {
            val t = Ceviri.cevir(l)!!; assertEquals(l, Ceviri.Tur.HATA, t.tur); assertFalse(t.metin, t.metin.contains(Regex("Unable|parse|required|Something|proxy")))
        }
        assertEquals(Ceviri.Tur.AYRINTI, Ceviri.cevir("WARNING: Unhandled condition 'x' while parsing RestoreRequestRules")!!.tur)
        assertEquals(Ceviri.Tur.AYRINTI, Ceviri.cevir("Yonkers: new OEM signature and certificate chain are bigger than the source")!!.tur)
        assertEquals(Ceviri.Tur.HATA, Ceviri.cevir("Status: X-Gold Baseband Update Failed. Defective Unit?")!!.tur)
        assertFalse(Ceviri.cevir("Done sending FirmwareUpdaterPreflight response")!!.metin.contains("Firmware"))
        assertEquals("Kurulum adımı sürüyor (işlem 85)", Ceviri.cevir("Unknown operation (85)")!!.metin)
    }

    @Test fun yazilim() {
        val json = """{"name":"iPhone 13","identifier":"iPhone14,5","firmwares":[
            {"identifier":"iPhone14,5","version":"18.2","buildid":"22C152","sha1sum":"abc","filesize":7000000000,"url":"https://updates.cdn-apple.com/x/iPhone14,5_18.2_22C152_Restore.ipsw","releasedate":"2024-12-11T18:00:00Z","signed":true},
            {"identifier":"iPhone14,5","version":"18.1","buildid":"22B83","sha1sum":"def","filesize":6900000000,"url":"https://x/y.ipsw","releasedate":"2024-10-28","signed":false}]}"""
        val l = Yazilim.imzaliCoz(json)
        assertEquals(1, l.size); assertEquals("18.2", l[0].surum); assertEquals("iPhone14,5_18.2_22C152_Restore.ipsw", l[0].dosyaAdi)
        assertEquals(45.5, Yazilim.adimCoz("Sending filesystem now... [=====      ]  45.5%")!!.yuzde!!, 0.01)
        assertEquals("Sistem dosyaları gönderiliyor", Yazilim.adimCoz("Sending filesystem now...")!!.metin)
        assertTrue(Yazilim.dfuTalimati("iPhone9,3").contains("Sesi Kısma"))
        assertTrue(Yazilim.dfuTalimati("iPhone8,1").contains("Home"))
        // Bilgisayardaki .ipsw: BuildManifest'ten sürüm ve modeller
        val f = java.io.File.createTempFile("deneme", ".ipsw")
        java.util.zip.ZipOutputStream(f.outputStream()).use { z ->
            z.putNextEntry(java.util.zip.ZipEntry("BuildManifest.plist"))
            z.write("<?xml version=\"1.0\"?><plist version=\"1.0\"><dict><key>ProductVersion</key><string>17.6.1</string><key>ProductBuildVersion</key><string>21G93</string><key>SupportedProductTypes</key><array><string>iPhone14,5</string><string>iPhone14,4</string></array></dict></plist>".toByteArray())
            z.closeEntry()
        }
        val y = Yazilim.yerelOku(f)
        assertEquals("17.6.1", y.surum); assertEquals("21G93", y.yapi)
        assertTrue(y.uyar("iPhone14,5")); assertFalse(y.uyar("iPhone12,1"))
        val bos = java.io.File.createTempFile("bos", ".ipsw"); java.util.zip.ZipOutputStream(bos.outputStream()).use { it.putNextEntry(java.util.zip.ZipEntry("x.txt")); it.closeEntry() }
        assertTrue(runCatching { Yazilim.yerelOku(bos) }.exceptionOrNull()!!.message!!.contains(".ipsw"))
        f.delete(); bos.delete()
        assertTrue(Yazilim.hataAciklama("ERROR: This device isn't eligible for the requested build.").contains("imzalamıyor"))
    }

    @Test fun kurulum() {
        assertEquals("Activated", Kurulum.durumCoz("ActivationState: Activated\n"))
        assertEquals(Kurulum.Sonuc.TAMAM, Kurulum.aktiveCoz(Araclar.Sonuc(0, "Successfully activated device.\n", "")).sonuc)
        assertEquals(Kurulum.Sonuc.ZATEN, Kurulum.aktiveCoz(Araclar.Sonuc(0, "Activation server reports that device is already activated.\n", "")).sonuc)
        val kilit = Kurulum.aktiveCoz(Araclar.Sonuc(255, "", "Server requires input for 'Apple ID' but we're not running interactively.\nFailed to activate device.\n"))
        assertEquals(Kurulum.Sonuc.KILITLI, kilit.sonuc); assertTrue(kilit.mesaj.contains("iCloud"))
        val form = Kurulum.aktiveCoz(Araclar.Sonuc(1, "", "Server reports:\nActivation Lock\nCIHAZIO_ALAN\tlogin\tApple ID\t0\nServer requires input for 'Apple ID' but we're not running interactively.\nCIHAZIO_ALAN\tpassword\tPassword\t1\nServer requires input for 'Password' but we're not running interactively.\nFailed to activate device.\n"))
        assertEquals(Kurulum.Sonuc.KILITLI, form.sonuc); assertEquals(listOf("login", "password"), form.alanlar.map { it.anahtar }); assertTrue(form.alanlar[1].gizli); assertFalse(form.yanlis)
        assertEquals("Şifre", Kurulum.etiketTr(form.alanlar[1])); assertTrue(Kurulum.etiketTr(form.alanlar[0]).startsWith("Apple hesabı"))
        val yanlis = Kurulum.aktiveCoz(Araclar.Sonuc(1, "", "CIHAZIO_ALAN\tlogin\tApple ID\t0\nCIHAZIO_YANLIS\nServer requires input for 'Apple ID' but we're not running interactively.\n"))
        assertTrue(yanlis.yanlis); assertTrue(yanlis.mesaj.contains("yanlış"))
        val sv = Kurulum.aktiveCoz(Araclar.Sonuc(255, "", "Server reports:\nThe SIM card inserted in this iPhone does not appear to be supported.\n"))
        assertEquals(Kurulum.Sonuc.HATA, sv.sonuc); assertTrue(sv.mesaj.contains("SIM card"))
        assertTrue(Kurulum.aktiveCoz(Araclar.Sonuc(255, "", "Failed to send request or retrieve response.\n")).mesaj.contains("İnternet"))
        assertEquals(Kurulum.Sonuc.TAMAM, Kurulum.atlaCoz(Araclar.Sonuc(0, "TAMAM\n", "")).sonuc)
        assertTrue(Kurulum.atlaCoz(Araclar.Sonuc(1, "HATA: telefon reddetti: <dict><key>ErrorType</key></dict> (0)\n", "")).mesaj.contains("tamamlanmış"))
        assertTrue(Kurulum.EKRANLAR.keys.containsAll(listOf("Location", "AppleID", "Passcode", "Siri")))
    }

    @Test fun genelIlerleme() {
        val g = GenelIlerleme()
        val satirlar = listOf("Extracting BuildManifest from IPSW", "Extracting:  50.0%", "Getting ApNonce in normal mode... 01 02", "Sending TSS request attempt 1... response successfully received",
            "Personalizing IMG4 component iBSS...", "Entering recovery mode...", "Sending iBEC (1234 bytes)...", "Uploading:  50.0%", "Personalizing IMG4 component RestoreSEP...",
            "Updating SE Firmware", "Installing firmware", "Sending data (1234 bytes)...", "Waiting for device to enter restore mode...", "Device 0001 has successfully entered restore mode",
            "Flashing firmware (18)", "Waiting for NAND (28)", "Creating partition map (11)", "About to send filesystem...", "Sending filesystem now...",
            "Uploading filesystem:  20.0%", "Uploading filesystem:  50.0%", "Uploading filesystem: 100.0%", "Done sending filesystem", "Verifying restore (15)", "Verifying filesystem:  50.0%",
            "Flashing firmware (18)", "Flashing firmware:  50.0%", "Yonkers,SysTopPatch1:  45.0%", "Updating Baseband in progress...", "Unknown operation (85)", "Status: Restore Finished", "DONE")
        var onceki = 0.0; val d = mutableMapOf<String, Double>()
        for (l in satirlar) { val v = g.satir(l); assertTrue("$l: $v < $onceki", v >= onceki); onceki = v; d[l] = v }
        // Dosya gönderme başlamadan çubuk %15'i geçmez (erken "Personalizing", "Flashing", "Sending data" satırları atlatmaz)
        assertTrue("${d["Creating partition map (11)"]}", d.getValue("Creating partition map (11)") <= 0.15)
        assertEquals(0.375, d.getValue("Uploading filesystem:  50.0%"), 0.005)
        assertEquals(0.60, d.getValue("Uploading filesystem: 100.0%"), 0.005)
        assertEquals(0.675, d.getValue("Verifying filesystem:  50.0%"), 0.005)
        assertEquals(0.86, d.getValue("Flashing firmware:  50.0%"), 0.005)
        assertEquals(1.0, d.getValue("DONE"), 0.0001)
    }

    @Test fun ses() {
        // Ses kartı olmayan ortamda da hata fırlatmamalı (arka planda çalar)
        Ses.cal(true); Ses.cal(false); Thread.sleep(300)
        Bildirim.goster(true, "Yazılım yükleme tamamlandı", "iPhone 13: bitti")
        assertEquals("Yazılım yükleme tamamlandı", Bildirim.acik?.second)
    }

    @Test fun esles() {
        val ok = Kurulum.eslesCoz(Araclar.Sonuc(0, "ESLESME oturum -21\nESLESME kayit_sil 0\nESLESME baglanti 0\nESLESME esles 0\nESLESME oturum2 0\nTAMAM\n", ""))
        assertTrue(ok.ok); assertTrue(ok.kayitYenilendi); assertTrue(ok.mesaj.contains("yeniden eşleşildi"))
        assertTrue(Kurulum.eslesCoz(Araclar.Sonuc(0, "ESLESME oturum 0\nTAMAM\n", "")).let { it.ok && !it.kayitYenilendi })
        val k = Kurulum.eslesCoz(Araclar.Sonuc(1, "ESLESME oturum -5\nESLESME kayit_sil 0\nESLESME baglanti 0\nESLESME esles -19\nHATA: eşleşilemedi (-19)\n", ""))
        assertFalse(k.ok); assertTrue(k.mesaj, k.mesaj.contains("güven", ignoreCase = true))
        val a = Kurulum.aktiveCoz(Araclar.Sonuc(1, "", "Failed to connect to lockdownd (-21)\n"))
        assertTrue(a.bekle); assertTrue(a.mesaj, a.mesaj.contains("geçersiz"))
    }

    @Test fun eslesmeYenileCeviri() {
        assertTrue(Ceviri.cevir("Could not connect to lockdownd: Invalid HostID (-21)")!!.metin.contains("eşleşme kaydı geçersiz"))
        assertTrue(Ceviri.cevir("CIHAZIO_ESLESME yenileniyor -21")!!.metin.contains("yeniden eşleşiliyor"))
        assertEquals(Ceviri.Tur.BASARI, Ceviri.cevir("CIHAZIO_ESLESME sonuc 0")!!.tur)
        assertTrue(Ceviri.cevir("CIHAZIO_GUVEN")!!.metin.contains("Güven"))
        assertEquals(Ceviri.Tur.AYRINTI, Ceviri.cevir("CIHAZIO_KAYIT yerel_okundu")!!.tur)
        assertTrue(Yazilim.hataAciklama("Unable to place device into recovery mode from normal mode").contains("kurtarma moduna alınamadı"))
    }

    @Test fun kontrolIphone() {
        val info = mapOf("BasebandVersion" to "2.20.03", "SIMStatus" to "kCTSIMSupportSIMStatusReady", "WiFiAddress" to "aa:bb", "BluetoothAddress" to "",
            "ActivationState" to "Activated", "RegionInfo" to "LL/A", "InternationalMobileEquipmentIdentity" to "356000000000000")
        val bat = mapOf("ExternalConnected" to true, "BatteryIsCharging" to true)
        val ioreg = mapOf("InstantAmperage" to 450L, "Voltage" to 4100L, "AdapterDetails" to mapOf("Watts" to 5L))
        val bulut = mapOf("OrganizationName" to "Acme Ltd", "ConfigurationURL" to "https://mdm.acme.com", "IsSupervised" to true)
        val k = Kontrol.iphone(info, bat, ioreg, bulut, null).associateBy { it.k }
        assertEquals("ok", k["sarjgirisi"]!!.r); assertTrue(k["sarjgirisi"]!!.n.contains("450 mA"))
        assertEquals("ok", k["modem"]!!.r); assertEquals("ok", k["sim"]!!.r)
        assertEquals("fail", k["wifibt"]!!.r); assertTrue(k["wifibt"]!!.n.contains("Bluetooth"))
        assertEquals("skip", k["bolge"]!!.r); assertTrue(k["bolge"]!!.n.startsWith("ABD"))
        assertEquals("fail", k["mdm"]!!.r); assertTrue(k["mdm"]!!.n.contains("Acme"))
        val temiz = Kontrol.iphone(info + ("RegionInfo" to "TU/A") + ("BasebandVersion" to ""), mapOf("ExternalConnected" to false), null, emptyMap<String, Any>(), null).associateBy { it.k }
        assertEquals("fail", temiz["sarjgirisi"]!!.r); assertEquals("fail", temiz["modem"]!!.r)
        assertEquals("ok", temiz["bolge"]!!.r); assertEquals("ok", temiz["mdm"]!!.r)
        // Kontroller test sonucuna eklenir
        val d = Cihaz(Cihaz.Tur.IPHONE, "u", model = "iPhone 13", kontroller = temiz.values.toList())
        assertTrue(d.test().items.any { it.k == "mdm" })
    }

    @Test fun kontrolAndroid() {
        val g = Kontrol.AndroidGirdi(
            props = mapOf("gsm.sim.state" to "READY,ABSENT", "gsm.sim.operator.alpha" to "Turkcell,", "gsm.version.baseband" to "G991BXXU5,G991BXXU5", "ro.boot.verifiedbootstate" to "green", "ro.boot.warranty_bit" to "0"),
            battery = "Current Battery Service state:\n  AC powered: false\n  USB powered: true\n  Wireless powered: false\n  Max charging current: 500000\n  level: 80",
            su = "",
            sensors = "Sensor List:\n0x0000000b) LSM6DSO Accelerometer | STM | ver: 1\n0x0000000c) LSM6DSO Gyroscope | STM\n0x0000000d) TMD4910 Proximity Sensor | AMS\n0x0000000e) TMD4910 Light Sensor | AMS\n0x0000000f) AK09918 Magnetic field Sensor | AKM",
            camera = "Number of camera devices: 4\nNumber of normal camera devices: 3",
            getevent = "add device 1: /dev/input/event1\n  name:     \"gpio_keys\"\n  events:\n    KEY (0001): KEY_VOLUMEDOWN\nadd device 2: /dev/input/event2\n  name:     \"sec_touchscreen\"\n  events:\n    ABS (0003): ABS_MT_SLOT : value 0\n                ABS_MT_POSITION_X : value 0",
            dpm = "no owners",
            meminfo = "MemTotal:        7612344 kB",
        )
        val k = Kontrol.android(g).associateBy { it.k }
        assertEquals("ok", k["sarjgirisi"]!!.r); assertTrue(k["sarjgirisi"]!!.n.contains("500 mA"))
        assertEquals("ok", k["sim"]!!.r); assertTrue(k["sim"]!!.n.contains("Turkcell"))
        assertEquals("G991BXXU5", k["modem"]!!.n)
        assertEquals("ok", k["root"]!!.r); assertEquals("ok", k["mdm"]!!.r)
        assertEquals("ok", k["dokunpanel"]!!.r); assertTrue(k["dokunpanel"]!!.n.contains("sec_touchscreen"))
        assertEquals("ok", k["sensorler"]!!.r); assertTrue(k["sensorler"]!!.n.contains("Pusula"))
        assertEquals("ok", k["kameralar"]!!.r); assertEquals("8 GB", k["ram"]!!.n)
        val kotu = Kontrol.android(Kontrol.AndroidGirdi(mapOf("ro.boot.verifiedbootstate" to "orange"), "  USB powered: false\n  AC powered: false", "/system/xbin/su",
            "0x1) BMI Accelerometer", "Number of camera devices: 1", "add device 1: /dev/input/event1\n  name:     \"gpio_keys\"",
            "Device owner (User 0): ComponentInfo{com.acme.mdm/com.acme.mdm.Admin}", "")).associateBy { it.k }
        assertEquals("fail", kotu["sarjgirisi"]!!.r); assertEquals("fail", kotu["root"]!!.r)
        assertEquals("fail", kotu["mdm"]!!.r); assertTrue(kotu["mdm"]!!.n.contains("com.acme.mdm"))
        assertEquals("fail", kotu["dokunpanel"]!!.r); assertEquals("fail", kotu["sensorler"]!!.r); assertEquals("fail", kotu["kameralar"]!!.r)
    }
}
