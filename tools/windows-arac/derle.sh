#!/bin/bash
# iPhone araçlarını (libimobiledevice, irecovery, idevicerestore) resmi kaynaklardan Windows (x64) için derler.
# Linux'ta mingw-w64 ile çapraz derleme; bağımlılıklar statik bağlanır, sonuçta tek başına çalışan .exe dosyaları çıkar.
# Kullanım: tools/windows-arac/derle.sh <çalışma klasörü>   (çıktı: <klasör>/out/bin/*.exe)
set -euo pipefail
D=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
W=${1:?çalışma klasörü}; mkdir -p "$W/src"; cd "$W"
P=$W/out; H=x86_64-w64-mingw32; J=$(nproc)
export PKG_CONFIG_LIBDIR=$P/lib/pkgconfig PKG_CONFIG_PATH= CFLAGS="-O2 -I$P/include" LDFLAGS="-L$P/lib -static-libgcc" CPPFLAGS="-I$P/include"
get() { [ -d src/$1 ] || git -c advice.detachedHead=false clone -q --depth 1 ${3:+-b $3} https://github.com/$2 src/$1; }
done_() { [ -f $P/.ok-$1 ]; }; ok() { touch $P/.ok-$1; }
mkdir -p $P/lib
# Kaynaklar Windows'taki büyük harfli kütüphane adlarını kullanıyor (Iphlpapi, Ws2_32...); Linux'taki mingw küçük harfli
for l in Iphlpapi:iphlpapi Ws2_32:ws2_32 Setupapi:setupapi Crypt32:crypt32 Bcrypt:bcrypt; do
  ln -sf /usr/$H/lib/lib${l#*:}.a $P/lib/lib${l%%:*}.a; done

get zlib madler/zlib v1.3.1
done_ zlib || { cd src/zlib; make -f win32/Makefile.gcc PREFIX=$H- -j$J libz.a >/dev/null
  install -D libz.a $P/lib/libz.a; mkdir -p $P/include; install -m644 zlib.h zconf.h $P/include/
  mkdir -p $P/lib/pkgconfig; printf 'prefix=%s\nlibdir=${prefix}/lib\nincludedir=${prefix}/include\nName: zlib\nDescription: zlib\nVersion: 1.3.1\nLibs: -L${libdir} -lz\nCflags: -I${includedir}\n' $P > $P/lib/pkgconfig/zlib.pc
  cd $W; ok zlib; }

get openssl openssl/openssl openssl-3.0.15
done_ openssl || { cd src/openssl; ./Configure mingw64 --cross-compile-prefix=$H- no-shared no-tests --prefix=$P --libdir=lib >/dev/null
  make -j$J >/dev/null; make install_sw >/dev/null; cd $W; ok openssl; }

get libzip nih-at/libzip v1.11.2
done_ libzip || { mkdir -p src/libzip/b && cd src/libzip/b
  cmake .. -DCMAKE_SYSTEM_NAME=Windows -DCMAKE_C_COMPILER=$H-gcc -DCMAKE_RC_COMPILER=$H-windres -DCMAKE_INSTALL_PREFIX=$P -DCMAKE_PREFIX_PATH=$P \
    -DBUILD_SHARED_LIBS=OFF -DENABLE_BZIP2=OFF -DENABLE_LZMA=OFF -DENABLE_ZSTD=OFF -DENABLE_GNUTLS=OFF -DENABLE_MBEDTLS=OFF -DENABLE_OPENSSL=OFF \
    -DBUILD_TOOLS=OFF -DBUILD_REGRESS=OFF -DBUILD_EXAMPLES=OFF -DBUILD_DOC=OFF -DBUILD_OSSFUZZ=OFF >/dev/null
  make -j$J >/dev/null; make install >/dev/null; cd $W; ok libzip; }

get curl curl/curl curl-8_11_1
done_ curl || { cd src/curl; autoreconf -fi >/dev/null 2>&1
  ./configure --host=$H --prefix=$P --disable-shared --enable-static --with-schannel --without-libpsl --without-brotli --without-zstd --without-libidn2 --without-nghttp2 \
    --disable-ldap --disable-manual --disable-docs >/dev/null
  make -j$J >/dev/null; make install >/dev/null; cd $W; ok curl; }

lib() {  # name repo [extra configure args]
  local n=$1 r=$2; shift 2; get $n $r
  done_ $n || { cd src/$n; NOCONFIGURE=1 ./autogen.sh >/dev/null 2>&1
    ./configure --host=$H --prefix=$P --disable-shared --enable-static "$@" >/dev/null
    make -j$J >/dev/null; make install >/dev/null; cd $W; ok $n; }
}
# Statik OpenSSL ve curl Windows sistem kütüphanelerini ister
export LIBS="-lcrypt32 -lws2_32 -liphlpapi -lbcrypt -lsetupapi -lsecur32 -luser32 -lgdi32 -ladvapi32"
lib libplist libimobiledevice/libplist --without-cython
lib glue libimobiledevice/libimobiledevice-glue
lib libusbmuxd libimobiledevice/libusbmuxd
get libtatsu libimobiledevice/libtatsu
# Apple imza sunucusu (TSS) bağlantısı Windows'ta:
#  - schannel sertifika iptal (CRL/OCSP) kontrolüne ulaşamayınca bağlantıyı reddediyor: "best effort" yapılır
#  - bağlantı hataları yalnızca hata ayıklama modunda yazılıyordu: her zaman yazılsın (sebebi kullanıcı görsün)
#  - https adresleri olmazsa Apple'ın http adresleri de denensin (iTunes'un da kullandığı adresler)
if ! grep -q CURLSSLOPT_REVOKE_BEST_EFFORT src/libtatsu/src/tss.c; then
  perl -0pi -e 's/(static void error\(const char\* fmt, \.\.\.\)\n\{\n\tva_list args;\n)\s*if \(debug_level < 1\)\n\s*return;\n/$1/' src/libtatsu/src/tss.c
  perl -0pi -e 's/(\t\tcurl_easy_setopt\(handle, CURLOPT_ERRORBUFFER, curl_error_message\);\n)/$1\t\tcurl_easy_setopt(handle, CURLOPT_SSL_OPTIONS, (long)(CURLSSLOPT_REVOKE_BEST_EFFORT | CURLSSLOPT_NATIVE_CA));\n\t\tcurl_easy_setopt(handle, CURLOPT_CONNECTTIMEOUT, 20L);\n/' src/libtatsu/src/tss.c
  perl -0pi -e 's/\} while \(ssl_verify && strncmp\(url, "http:", 5\) == 0\);/} while (0);/' src/libtatsu/src/tss.c
  grep -q CURLSSLOPT_REVOKE_BEST_EFFORT src/libtatsu/src/tss.c && grep -q "} while (0);" src/libtatsu/src/tss.c || { echo "libtatsu yaması uygulanamadı"; exit 1; }
  rm -f $P/.ok-libtatsu $P/.ok-idevicerestore
fi
lib libtatsu libimobiledevice/libtatsu
get libimobiledevice libimobiledevice/libimobiledevice
# common/debug.c Windows'ta GetLocalTime için windows.h'yi eklemiyor
grep -q "include <windows.h>" src/libimobiledevice/common/debug.c || sed -i 's|#include <time.h>|#include <time.h>\n#ifdef _WIN32\n#include <windows.h>\n#endif|' src/libimobiledevice/common/debug.c
# Eşleşme kaydı yerel yedek depo (Apple servisi kaydı yazmazsa)
U=src/libimobiledevice/common/userpref.c
if ! grep -q cz_orig_save_pair_record $U; then
  sed -i 's/^userpref_error_t userpref_save_pair_record(/userpref_error_t cz_orig_save_pair_record(/; s/^userpref_error_t userpref_read_pair_record(/userpref_error_t cz_orig_read_pair_record(/; s/^userpref_error_t userpref_delete_pair_record(/userpref_error_t cz_orig_delete_pair_record(/' $U
  cat "$D/userpref-yerel.c" >> $U
fi
# Eski (geçersiz) eşleşme kaydı varsa kendiliğinden silinip yeniden eşleşilsin
L=src/libimobiledevice/src/lockdown.c
if ! grep -q cz_orig_handshake $L; then
  sed -i 's/^lockdownd_error_t lockdownd_client_new_with_handshake(idevice_t device, lockdownd_client_t \*client, const char \*label)$/static lockdownd_error_t cz_orig_handshake(idevice_t device, lockdownd_client_t *client, const char *label)/' $L
  grep -q "^static lockdownd_error_t cz_orig_handshake" $L || { echo "lockdown.c yaması uygulanamadı"; exit 1; }
  cat "$D/lockdown-yenile.c" >> $L
fi
lib libimobiledevice libimobiledevice/libimobiledevice --without-cython --enable-debug
lib libirecovery libimobiledevice/libirecovery
# libtatsu değişince yeniden bağlansın
done_ idevicerestore || [ ! -f src/idevicerestore/Makefile ] || (cd src/idevicerestore && make clean >/dev/null 2>&1 || true)
lib idevicerestore libimobiledevice/idevicerestore LIBS="-lcrypt32 -lws2_32 -liphlpapi -lbcrypt -lsetupapi -lsecur32"

# Aktivasyon (Apple'ın aktivasyon sunucusu) için libxml2 + libideviceactivation
get libxml2 GNOME/libxml2 v2.13.5
done_ libxml2 || { mkdir -p src/libxml2/b && cd src/libxml2/b
  cmake .. -DCMAKE_SYSTEM_NAME=Windows -DCMAKE_C_COMPILER=$H-gcc -DCMAKE_RC_COMPILER=$H-windres -DCMAKE_INSTALL_PREFIX=$P -DBUILD_SHARED_LIBS=OFF \
    -DLIBXML2_WITH_ICONV=OFF -DLIBXML2_WITH_LZMA=OFF -DLIBXML2_WITH_ZLIB=OFF -DLIBXML2_WITH_PYTHON=OFF -DLIBXML2_WITH_TESTS=OFF -DLIBXML2_WITH_PROGRAMS=OFF \
    -DLIBXML2_WITH_HTTP=OFF -DLIBXML2_WITH_FTP=OFF -DLIBXML2_WITH_MODULES=OFF -DLIBXML2_WITH_THREADS=ON >/dev/null
  make -j$J >/dev/null; make install >/dev/null; cd $W; ok libxml2; }
get libideviceactivation libimobiledevice/libideviceactivation
# iCloud (Aktivasyon Kilidi) formu: program alanları (Apple hesabı, şifre) kullanıcıya sorar ve ortam değişkeniyle geri verir.
#  - sunucunun istediği her alan "CIHAZIO_ALAN<TAB>anahtar<TAB>etiket<TAB>gizli" satırıyla bildirilir
#  - CIHAZIO_ALAN_<anahtar> ortam değişkeni varsa alan onunla doldurulur; form ikinci kez gelirse (yanlış bilgi) CIHAZIO_YANLIS yazılır
F=src/libideviceactivation/tools/ideviceactivation.c
if ! grep -q CIHAZIO_ALAN $F; then
  perl -0pi -e 's/(\nstatic void print_usage)/\nstatic int cihazio_doldu = 0, cihazio_tekrar = 0;\n$1/' $F
  perl -0pi -e 's/\t+fprintf\(stderr, "Server requires input for \x27%s\x27 but we\x27re not running interactively\.\\n", field_label \? field_label : field_key\);\n\t+strcpy\(input, ""\);\n\t+interactive_count\+\+;\n/\t\t\t\t\t\t\t\t\t{ int cz_secure = idevice_activation_response_field_secure_input(response, field_key);\n\t\t\t\t\t\t\t\t\tfprintf(stderr, "CIHAZIO_ALAN\\t%s\\t%s\\t%d\\n", field_key, field_label ? field_label : field_key, cz_secure);\n\t\t\t\t\t\t\t\t\tchar cz_env[300]; snprintf(cz_env, sizeof cz_env, "CIHAZIO_ALAN_%s", field_key);\n\t\t\t\t\t\t\t\t\tconst char *cz_v = getenv(cz_env);\n\t\t\t\t\t\t\t\t\tif (cz_v \&\& !cihazio_tekrar) { strncpy(input, cz_v, 1023); input[1023] = 0; cihazio_doldu = 1; }\n\t\t\t\t\t\t\t\t\telse { if (cz_v) fprintf(stderr, "CIHAZIO_YANLIS\\n");\n\t\t\t\t\t\t\t\t\t\tfprintf(stderr, "Server requires input for \x27%s\x27 but we\x27re not running interactively.\\n", field_label ? field_label : field_key);\n\t\t\t\t\t\t\t\t\t\tstrcpy(input, ""); interactive_count++; } }\n/' $F
  perl -0pi -e 's/(\t+\} while\(field_key\);\n)/$1\t\t\t\t\tif (cihazio_doldu) cihazio_tekrar = 1;\n/' $F
  grep -q "CIHAZIO_ALAN_%s" $F && grep -q "if (cihazio_doldu) cihazio_tekrar = 1;" $F && grep -q "static int cihazio_doldu" $F || { echo "ideviceactivation yaması uygulanamadı"; exit 1; }
  rm -f $P/.ok-libideviceactivation
fi
# lockdownd bağlantı hatasının kodu da yazılsın (sebebi görmek için)
if ! grep -q "Failed to connect to lockdownd (%d)" $F; then
  perl -0pi -e 's/if \(LOCKDOWN_E_SUCCESS != lockdownd_client_new_with_handshake\(device, &lockdown, "ideviceactivation"\)\) \{\n\t\tfprintf\(stderr, "Failed to connect to lockdownd\\n"\);/lockdownd_error_t cz_le;\n\tif (LOCKDOWN_E_SUCCESS != (cz_le = lockdownd_client_new_with_handshake(device, &lockdown, "ideviceactivation"))) {\n\t\tfprintf(stderr, "Failed to connect to lockdownd (%d)\\n", cz_le);/' $F
  grep -q "Failed to connect to lockdownd (%d)" $F || { echo "ideviceactivation hata kodu yaması uygulanamadı"; exit 1; }
  rm -f $P/.ok-libideviceactivation
fi
CFLAGS="$CFLAGS -DLIBXML_STATIC -DCURL_STATICLIB" lib libideviceactivation libimobiledevice/libideviceactivation
# Kurulum ekranlarını atlama aracı (Apple Configurator'ın da kullandığı MCInstall servisi)
$H-gcc -O2 -static -I$P/include "$D/cihazio-kurulum.c" -o $P/bin/cihazio-kurulum.exe -L$P/lib \
  -limobiledevice-1.0 -lusbmuxd-2.0 -limobiledevice-glue-1.0 -lplist-2.0 -lssl -lcrypto $LIBS -lole32 -lshell32
ls -la $P/bin/*.exe
