#!/bin/sh
# e-Devlet IMEI köprüsünü Cloudflare'e yükler. Cloudflare API anahtarı ortamdan/vekilden gelir.
cd "$(dirname "$0")"
curl -s -X PUT https://api.cloudflare.com/client/v4/accounts/e3b318cbbcd578ebc7cf18101fa11d18/workers/scripts/cep-atolyesi-imei \
  -H "Authorization: Bearer ${CF_TOKEN:-dummy}" \
  -F 'metadata={"main_module":"imei-worker.js","compatibility_date":"2025-01-01"};type=application/json' \
  -F 'imei-worker.js=@imei-worker.js;type=application/javascript+module' | python3 -c "import json,sys;d=json.load(sys.stdin);print('yüklendi' if d['success'] else d['errors'])"
