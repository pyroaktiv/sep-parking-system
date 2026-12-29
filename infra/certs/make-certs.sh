#!/usr/bin/env bash
# Pravi TLS sertifikat za svaki servis lokalnim CA-om (mkcert) i upisuje ga među tajne servisa:
#   infra/secrets/<servis>/tls_cert   sertifikat (PEM)
#   infra/secrets/<servis>/tls_key    privatni ključ (PEM) – tajna
#   infra/secrets/<servis>/ca_cert    javni sertifikat lokalnog CA, da bi servis verovao drugima
# Ništa od ovoga se ne komituje. Pre prvog pokretanja: `mkcert -install` (CA u sistem i pregledač).
set -euo pipefail
mkdir -p "$(dirname "$0")/../secrets"
cd "$(dirname "$0")/../secrets"
umask 077
CAROOT="$(mkcert -CAROOT)"

# servis -> imena u sertifikatu (javno ime sistema, ime Docker servisa, localhost)
declare -A NAMES=(
  [parking-backend]="parking.local parking-backend localhost 127.0.0.1"
  [parking-frontend]="parking.local parking-frontend localhost 127.0.0.1"
  [psp-core]="psp.local psp-core localhost 127.0.0.1"
  [bank-plugin]="psp.local bank-plugin localhost 127.0.0.1"
  [crypto-plugin]="psp.local crypto-plugin localhost 127.0.0.1"
  [paypal-plugin]="psp.local paypal-plugin localhost 127.0.0.1"
  [psp-gateway]="psp.local psp-gateway localhost 127.0.0.1"
  [psp-frontend]="psp.local psp-frontend localhost 127.0.0.1"
  [bank-backend]="bank.local bank-backend localhost 127.0.0.1"
  [bank-frontend]="bank.local bank-frontend localhost 127.0.0.1"
  [demo-shop]="shop.local demo-shop localhost 127.0.0.1"
)

for svc in "${!NAMES[@]}"; do
  mkdir -p "$svc"
  if [[ -f "$svc/tls_cert" ]]; then continue; fi
  # shellcheck disable=SC2086
  mkcert -cert-file "$svc/tls_cert" -key-file "$svc/tls_key" ${NAMES[$svc]} >/dev/null 2>&1
  cp "$CAROOT/rootCA.pem" "$svc/ca_cert"
  echo "  + $svc: ${NAMES[$svc]}"
done
# Kontejneri ne rade kao root, pa ključ mora biti čitljiv (direktorijum ostaje 700 za vlasnika).
chmod 644 */tls_key */tls_cert */ca_cert
echo "Gotovo. U /etc/hosts dodaj: 127.0.0.1 parking.local psp.local bank.local shop.local"
