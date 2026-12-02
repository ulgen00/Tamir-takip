#!/bin/sh
# Sunucuyu Cloudflare'e yükler (bütün modüller). Cloudflare API anahtarı ortamdan/vekilden gelir.
cd "$(dirname "$0")"
curl -s -X PUT https://api.cloudflare.com/client/v4/accounts/e3b318cbbcd578ebc7cf18101fa11d18/workers/scripts/cep-atolyesi-api \
  -H "Authorization: Bearer ${CF_TOKEN:-dummy}" \
  -F 'metadata={"main_module":"api-worker.js","compatibility_date":"2024-11-01","bindings":[{"type":"d1","name":"DB","id":"d80d0c40-cc4f-4dd9-8249-38961085cb9a"}],"keep_bindings":["secret_text","plain_text"]};type=application/json' \
  $(for f in *.js; do printf -- '-F %s=@%s;type=application/javascript+module ' "$f" "$f"; done) | python3 -c "import json,sys;d=json.load(sys.stdin);print('yüklendi' if d['success'] else d['errors'])"
