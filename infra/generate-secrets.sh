#!/usr/bin/env bash
# Generiše sve tajne za razvoj u infra/secrets/<servis>/<ime> (openssl rand).
# Postojeće tajne se ne prepisuju; za nove vrednosti obriši fajl ili ceo direktorijum.
set -euo pipefail
mkdir -p "$(dirname "$0")/secrets"
cd "$(dirname "$0")/secrets"
umask 077

key()      { openssl rand -base64 32; }          # 256-bitni ključ, base64
password() { openssl rand -base64 24 | tr -d '/+=' | cut -c1-24; }

# put <servis> <ime> <vrednost>: upisuje samo ako tajna još ne postoji
put() {
  mkdir -p "$1"
  if [[ ! -f "$1/$2" ]]; then printf '%s' "$3" > "$1/$2"; echo "  + $1/$2"; fi
}
# share <ime-u-izvoru> <servis-izvor> <servis-cilj> <ime-u-cilju>: ista vrednost kod obe strane veze
share() {
  mkdir -p "$3"
  if [[ ! -f "$3/$4" ]]; then cp "$2/$1" "$3/$4"; echo "  = $3/$4 (isto kao $2/$1)"; fi
}

echo "Baze"
for sys in parking psp bank; do
  put "$sys-db" db_admin_password "$(password)"
  put "$sys-db" db_app_password "$(password)"
done
share db_app_password parking-db parking-backend db_app_password
share db_app_password psp-db     psp-core        db_app_password
share db_app_password bank-db    bank-backend    db_app_password

echo "Početne lozinke administratora (menjaju se pri prvoj prijavi)"
for svc in parking-backend psp-core bank-backend; do
  put "$svc" admin_initial_password "$(password)"
done

echo "PSP: ključ za šifrovanje tajni u bazi (AES-256-GCM)"
put psp-core secrets_key "$(key)"

echo "HMAC: parking <-> PSP (API ključ prodavca parkinga)"
put   parking-backend psp_hmac_key "$(key)"
share psp_hmac_key parking-backend psp-core merchant_parking_api_key

echo "HMAC: psp-core <-> plug-inovi"
put   psp-core plugin_card_key "$(key)"
put   psp-core plugin_qr_key "$(key)"
share plugin_card_key psp-core bank-plugin plugin_card_key
share plugin_qr_key   psp-core bank-plugin plugin_qr_key

echo "Kripto: ključ plug-ina (unosi se u PSP portalu pri registraciji) i Etherscan ključ (upisuje se ručno)"
put crypto-plugin plugin_crypto_key "$(key)"
put crypto-plugin etherscan_api_key ""
if [[ ! -s crypto-plugin/etherscan_api_key ]]; then echo "  ! upiši Etherscan ključ u crypto-plugin/etherscan_api_key"; fi

echo "PayPal: ključ plug-ina (unosi se u PSP portalu pri registraciji) i podaci sandbox aplikacije (upisuju se ručno)"
put paypal-plugin plugin_paypal_key "$(key)"
put paypal-plugin paypal_client_id ""
put paypal-plugin paypal_client_secret ""
for f in paypal_client_id paypal_client_secret; do
  if [[ ! -s paypal-plugin/$f ]]; then echo "  ! upiši podatak iz PayPal aplikacije u paypal-plugin/$f"; fi
done

echo "Demo prodavnica: API ključ iz PSP portala (upisuje se ručno)"
put demo-shop psp_api_key ""
if [[ ! -s demo-shop/psp_api_key ]]; then echo "  ! upiši API ključ prodavnice u demo-shop/psp_api_key"; fi

echo "HMAC: bank-plugin <-> banka (ključ partnera)"
put   bank-backend partner_psp_key "$(key)"
share partner_psp_key bank-backend bank-plugin bank_partner_key

echo "Banka: ključ za pan_hash (dve komponente) i CVK"
put bank-backend pan_key_part_1 "$(key)"
put bank-backend pan_key_part_2 "$(key)"
put bank-backend cvk "$(key)"

# Direktorijumi ostaju 700 (vidi ih samo vlasnik na računaru), a fajlovi 644, jer Compose montira
# fajl tajne sa istim pravima, a servisi u kontejneru ne rade kao root.
chmod 700 */
chmod 644 */*
echo "Gotovo. Sertifikati: infra/certs/make-certs.sh"
