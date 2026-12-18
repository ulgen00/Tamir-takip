/*
 * cihazio-kurulum: iPhone'un ilk kurulum ekranlarını (Kurulum Yardımcısı) atlatır.
 * Apple Configurator'ın da kullandığı MCInstall servisine "bulut yapılandırması" (SkipSetup listesi) yazar.
 * Yalnızca aktive edilmiş ve henüz kurulumu tamamlanmamış (yeni sıfırlanmış) telefonda işe yarar.
 * Aktivasyon (iCloud) kilidini aşmaz: kilitli telefon zaten aktive edilemez.
 *
 * Kullanım:
 *   cihazio-kurulum [-u UDID] atla ANAHTAR...   SkipSetup listesini yazar (ör. Location Siri Passcode ...)
 *   cihazio-kurulum [-u UDID] durum              Telefondaki yapılandırmayı yazdırır
 * Çıktı: son satır "TAMAM" ya da "HATA: ..." (çıkış kodu 0 / 1)
 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <libimobiledevice/libimobiledevice.h>
#include <libimobiledevice/lockdown.h>
#include <libimobiledevice/property_list_service.h>
#include <plist/plist.h>

static property_list_service_client_t svc = NULL;

static int fail(const char *msg, int code) {
	printf("HATA: %s (%d)\n", msg, code);
	fflush(stdout);
	return 1;
}

/* İstek gönderir, cevabı döner (çağıran serbest bırakır). Status "Acknowledged" değilse NULL. */
static plist_t istek(plist_t req, char *hata, size_t n) {
	plist_t res = NULL;
	property_list_service_error_t e = property_list_service_send_xml_plist(svc, req);
	plist_free(req);
	if (e != PROPERTY_LIST_SERVICE_E_SUCCESS) { snprintf(hata, n, "gönderilemedi (%d)", e); return NULL; }
	e = property_list_service_receive_plist(svc, &res);
	if (e != PROPERTY_LIST_SERVICE_E_SUCCESS || !res) { snprintf(hata, n, "cevap alınamadı (%d)", e); return NULL; }
	plist_t st = plist_dict_get_item(res, "Status");
	const char *s = st ? plist_get_string_ptr(st, NULL) : NULL;
	if (!s || strcmp(s, "Acknowledged") != 0) {
		char *xml = NULL; uint32_t len = 0;
		plist_t ed = plist_dict_get_item(res, "ErrorChain");
		plist_to_xml(ed ? ed : res, &xml, &len);
		snprintf(hata, n, "telefon reddetti: %s", xml ? xml : "?");
		if (xml) plist_mem_free(xml);
		plist_free(res);
		return NULL;
	}
	return res;
}

static plist_t tip(const char *t) {
	plist_t d = plist_new_dict();
	plist_dict_set_item(d, "RequestType", plist_new_string(t));
	return d;
}

int main(int argc, char **argv) {
	const char *udid = NULL;
	int i = 1;
	if (i + 1 < argc && strcmp(argv[i], "-u") == 0) { udid = argv[i + 1]; i += 2; }
	if (i >= argc) { printf("Kullanım: cihazio-kurulum [-u UDID] atla ANAHTAR... | durum\n"); return 2; }
	const char *komut = argv[i++];

	idevice_t dev = NULL;
	if (idevice_new_with_options(&dev, udid, IDEVICE_LOOKUP_USBMUX) != IDEVICE_E_SUCCESS)
		return fail("telefon bulunamadı", 0);
	lockdownd_client_t ld = NULL;
	lockdownd_error_t le = lockdownd_client_new_with_handshake(dev, &ld, "cihazio");
	if (le != LOCKDOWN_E_SUCCESS) { idevice_free(dev); return fail("telefonla eşleşilemedi (telefonda 'Bu bilgisayara güven' onayı gerekebilir)", le); }
	lockdownd_service_descriptor_t sd = NULL;
	le = lockdownd_start_service(ld, "com.apple.mobile.MCInstall", &sd);
	lockdownd_client_free(ld);
	if (le != LOCKDOWN_E_SUCCESS || !sd) { idevice_free(dev); return fail("yapılandırma servisi açılamadı", le); }
	property_list_service_error_t pe = property_list_service_client_new(dev, sd, &svc);
	lockdownd_service_descriptor_free(sd);
	if (pe != PROPERTY_LIST_SERVICE_E_SUCCESS) { idevice_free(dev); return fail("yapılandırma servisine bağlanılamadı", pe); }

	char hata[2048] = "";
	int sonuc = 0;
	plist_t r;
	/* Tanışma ve önbelleği boşaltma: eski sürümler istemeyebilir, hata önemsiz */
	if ((r = istek(tip("HelloHostIdentifier"), hata, sizeof hata))) plist_free(r);
	if ((r = istek(tip("Flush"), hata, sizeof hata))) plist_free(r);
	hata[0] = 0;

	if (strcmp(komut, "durum") == 0) {
		r = istek(tip("GetCloudConfiguration"), hata, sizeof hata);
		if (!r) sonuc = fail(hata, 0);
		else {
			plist_t c = plist_dict_get_item(r, "CloudConfiguration");
			char *xml = NULL; uint32_t len = 0;
			if (c) plist_to_xml(c, &xml, &len);
			printf("%s\nTAMAM\n", xml ? xml : "(yapılandırma yok)");
			if (xml) plist_mem_free(xml);
			plist_free(r);
		}
	} else if (strcmp(komut, "atla") == 0) {
		/* Telefondaki mevcut yapılandırma korunur, yalnızca atlanacak ekranlar ve gerekli bayraklar eklenir */
		plist_t cfg = NULL;
		r = istek(tip("GetCloudConfiguration"), hata, sizeof hata);
		if (r) { plist_t c = plist_dict_get_item(r, "CloudConfiguration"); if (c && plist_get_node_type(c) == PLIST_DICT) cfg = plist_copy(c); plist_free(r); }
		if (!cfg) cfg = plist_new_dict();
		plist_t skip = plist_new_array();
		for (; i < argc; i++) plist_array_append_item(skip, plist_new_string(argv[i]));
		plist_dict_set_item(cfg, "SkipSetup", skip);
		plist_dict_set_item(cfg, "AllowPairing", plist_new_bool(1));
		plist_dict_set_item(cfg, "CloudConfigurationUIComplete", plist_new_bool(1));
		plist_dict_set_item(cfg, "ConfigurationWasApplied", plist_new_bool(1));
		plist_dict_set_item(cfg, "PostSetupProfileWasInstalled", plist_new_bool(1));
		plist_dict_set_item(cfg, "ConfigurationSource", plist_new_uint(2));
		if (!plist_dict_get_item(cfg, "IsSupervised")) plist_dict_set_item(cfg, "IsSupervised", plist_new_bool(0));
		plist_dict_set_item(cfg, "IsMandatory", plist_new_bool(0));
		plist_dict_set_item(cfg, "IsMDMUnremovable", plist_new_bool(0));
		plist_t req = tip("SetCloudConfiguration");
		plist_dict_set_item(req, "CloudConfiguration", cfg);
		hata[0] = 0;
		r = istek(req, hata, sizeof hata);
		if (!r) sonuc = fail(hata, 0);
		else { plist_free(r); printf("TAMAM\n"); }
	} else {
		sonuc = fail("bilinmeyen komut", 0);
	}
	property_list_service_client_free(svc);
	idevice_free(dev);
	fflush(stdout);
	return sonuc;
}
