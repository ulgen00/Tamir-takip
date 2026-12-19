
/* ---- Cihazio: eşleşme kayıtları için yerel yedek depo ----
 * Windows'ta eşleşme kayıtları Apple Mobile Device Service'te tutulur. Servis kaydı yazmayı reddederse
 * (ya da okuyamazsa) kayıt %LOCALAPPDATA%\Cihazio\Lockdown\<UDID>.plist dosyasından kullanılır. */
#include <stdio.h>
#include <stdlib.h>
#include <direct.h>
static int cz_yol(const char *udid, char *yol, size_t n) {
	const char *k = getenv("LOCALAPPDATA");
	if (!k || !udid) return 0;
	char d[600];
	snprintf(d, sizeof d, "%s\\Cihazio", k); _mkdir(d);
	snprintf(d, sizeof d, "%s\\Cihazio\\Lockdown", k); _mkdir(d);
	snprintf(yol, n, "%s\\%s.plist", d, udid);
	return 1;
}
userpref_error_t userpref_save_pair_record(const char *udid, uint32_t device_id, plist_t pair_record)
{
	userpref_error_t r = cz_orig_save_pair_record(udid, device_id, pair_record);
	char yol[700]; int yerel = 0;
	if (cz_yol(udid, yol, sizeof yol)) {
		char *b = NULL; uint32_t n = 0;
		plist_to_bin(pair_record, &b, &n);
		FILE *f = b ? fopen(yol, "wb") : NULL;
		if (f) { yerel = fwrite(b, 1, n, f) == n; fclose(f); }
		free(b);
	}
	if (r != USERPREF_E_SUCCESS) fprintf(stderr, "CIHAZIO_KAYIT servis_yazmadi %d yerel %d\n", r, yerel);
	return (r == USERPREF_E_SUCCESS || yerel) ? USERPREF_E_SUCCESS : r;
}
/* Önce programın kendi kaydı okunur: Apple servisi eski kaydı silmeyip yenisini yazmazsa (Windows'ta olabiliyor)
   servisten okunan eski kayıt telefonda "Invalid HostID" hatası verir. */
userpref_error_t userpref_read_pair_record(const char *udid, plist_t *pair_record)
{
	char yol[700];
	if (cz_yol(udid, yol, sizeof yol)) {
		FILE *f = fopen(yol, "rb");
		if (f) {
			fseek(f, 0, SEEK_END); long n = ftell(f); fseek(f, 0, SEEK_SET);
			char *b = n > 0 ? malloc(n) : NULL;
			*pair_record = NULL;
			if (b && fread(b, 1, n, f) == (size_t)n) plist_from_memory(b, (uint32_t)n, pair_record, NULL);
			free(b); fclose(f);
			if (*pair_record) { fprintf(stderr, "CIHAZIO_KAYIT yerel_okundu\n"); return USERPREF_E_SUCCESS; }
		}
	}
	return cz_orig_read_pair_record(udid, pair_record);
}
userpref_error_t userpref_delete_pair_record(const char *udid)
{
	char yol[700];
	if (cz_yol(udid, yol, sizeof yol)) remove(yol);
	return cz_orig_delete_pair_record(udid);
}
