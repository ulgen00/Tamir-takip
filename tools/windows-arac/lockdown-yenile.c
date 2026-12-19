
/* ---- Cihazio: eşleşme kendiliğinden yenilensin ----
 * Telefon silinince (geri yükleme, sıfırlama) bilgisayardaki eski eşleşme kaydı geçersiz kalır ve
 * telefon "Invalid HostID" (-21) ya da SSL hatası döner. Bu durumda eski kayıt silinir, telefonla
 * yeniden eşleşilir ve bağlantı tekrar denenir. Telefon "Bu bilgisayara güven?" diye soruyorsa
 * ya da kilitliyse bir süre (en fazla ~90 sn) cevabı beklenir. */
lockdownd_error_t lockdownd_client_new_with_handshake(idevice_t device, lockdownd_client_t *client, const char *label)
{
	lockdownd_error_t ret = cz_orig_handshake(device, client, label);
	if (ret != LOCKDOWN_E_INVALID_HOST_ID && ret != LOCKDOWN_E_SSL_ERROR && ret != LOCKDOWN_E_INVALID_CONF)
		return ret;
	char *udid = NULL;
	idevice_get_udid(device, &udid);
	fprintf(stderr, "CIHAZIO_ESLESME yenileniyor %d\n", ret);
	if (udid) userpref_delete_pair_record(udid);
	free(udid);
	lockdownd_error_t p = LOCKDOWN_E_UNKNOWN_ERROR;
	int i;
	for (i = 0; i < 45; i++) {
		lockdownd_client_t c = NULL;
		if (lockdownd_client_new(device, &c, label) != LOCKDOWN_E_SUCCESS) { Sleep(2000); continue; }
		p = lockdownd_pair(c, NULL);
		lockdownd_client_free(c);
		if (p == LOCKDOWN_E_SUCCESS) break;
		if (p == LOCKDOWN_E_PAIRING_DIALOG_RESPONSE_PENDING) { if (i == 0) fprintf(stderr, "CIHAZIO_GUVEN\n"); }
		else if (p == LOCKDOWN_E_PASSWORD_PROTECTED) { if (i == 0) fprintf(stderr, "CIHAZIO_KILITLI\n"); }
		else if (p == LOCKDOWN_E_USER_DENIED_PAIRING) break;
		else if (i >= 2) break;
		Sleep(2000);
	}
	fprintf(stderr, "CIHAZIO_ESLESME sonuc %d\n", p);
	if (p != LOCKDOWN_E_SUCCESS) return ret;
	return cz_orig_handshake(device, client, label);
}
