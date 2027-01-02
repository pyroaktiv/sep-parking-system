# sep-parking-system

## Potrebno

JDK 21+, Node 20.19+, Docker sa Compose pluginom, `mkcert`.

## Prvo pokretanje

```bash
mkcert -install
infra/generate-secrets.sh
infra/certs/make-certs.sh
cp infra/.env.example infra/.env
echo "127.0.0.1 parking.local psp.local bank.local shop.local" | sudo tee -a /etc/hosts
```

## Pokretanje

```bash
cd infra && docker compose up --build
```

`generate-secrets.sh` dodaje samo tajne koje nedostaju, pa se posle izmene spiska tajni (npr. nov
`psp-core/secrets_key`) samo ponovo pokrene.

Isto važi i za `make-certs.sh` kada se doda nov servis (npr. `psp-gateway`).

`init.sql` se izvršava samo nad praznom bazom, pa posle njegove izmene baze treba obrisati
(`docker compose down -v`) i podići iznova.

## Više instanci PSP-a

```bash
cd infra && docker compose up -d --scale psp-core=3
```

`psp-gateway` deli zahteve svim instancama i nove uključuje sam, bez restarta.

## PSP portal

`https://psp.local:5174/prijava`, korisnik `admin`, početna lozinka je u
`infra/secrets/psp-core/admin_initial_password` i menja se pri prvoj prijavi. Zatim se podešava MFA: QR kod se
skenira aplikacijom Google ili Microsoft Authenticator, a pri svakoj sledećoj prijavi traži se kod. Prodavac parkinga
(`PARKING-NS-01`) i plug-inovi `CARD` i `QR` upisuju se pri prvom pokretanju psp-core-a; `QR` je
isključen dok plug-in ne bude spreman i uključuje se u portalu klijenta.

## Plaćanje kriptovalutom

Novac je test ETH na mreži Ethereum Sepolia. Pre prvog korišćenja:

1. Upisati Etherscan ključ u `infra/secrets/crypto-plugin/etherscan_api_key` i pokrenuti
   `docker compose up -d --force-recreate crypto-plugin`. Bez ključa se servis ne pokreće, a ostatak
   sistema radi normalno.
2. U PSP portalu, kao administrator, registrovati plug-in: šifra `CRYPTO`, adresa
   `https://crypto-plugin:8452/crypto`, ključ iz `infra/secrets/crypto-plugin/plugin_crypto_key`.
3. Prodavcu upisati adresu novčanika i uključiti pretplatu.

Novčanik prodavca ne sme da bude nalog u istom MetaMask-u iz kog kupac plaća: MetaMask odbija
transakciju sa poljem `data` ka sopstvenom nalogu.

## Plaćanje putem PayPal-a

Pre prvog korišćenja, na https://developer.paypal.com:

1. Napraviti sandbox nalog prodavca (*Business*) i kupca (*Personal*). Prodavcu dodati stanje ili račun u EUR, da
   PayPal uplatu ne bi ostavio na čekanju.
2. Pod *Apps & Credentials* napraviti aplikaciju za nalog prodavca i upisati *Client ID* i *Secret* u
   `infra/secrets/paypal-plugin/paypal_client_id` i `paypal_client_secret`, pa pokrenuti
   `docker compose up -d --force-recreate paypal-plugin`.
3. U PSP portalu, kao administrator, registrovati plug-in: šifra `PAYPAL`, adresa
   `https://paypal-plugin:8453/paypal`, ključ iz `infra/secrets/paypal-plugin/plugin_paypal_key`.
4. Prodavcu upisati PayPal ID trgovca (*Account ID* naloga prodavca, 13 znakova) i uključiti pretplatu.

## Demo prodavnica

Drugi klijent PSP-a, na `https://shop.local:5176`. Registruje se dok PSP radi:

1. U PSP portalu napraviti klijenta, pa prodavca sa šifrom `DEMO-SHOP-01`, webhook adresom
   `https://shop.local:5176/api/psp/webhook` i adresom `https://shop.local:5176/rezultat` za sva tri povratka.
2. API ključ, koji se prikazuje samo jednom, upisati u `infra/secrets/demo-shop/psp_api_key` i pokrenuti
   `docker compose up -d --force-recreate demo-shop`.
3. Uključiti pretplate; za karticu je `MERCHANT_ID` kod banke `BANK-MERCH-0001`.

## Test 1: 2000 kupaca istovremeno

Svi kupci se prvo prijave, a zatim u istom trenutku kupuju i plaćaju istom karticom. Komande su za Git Bash, iz korena
repozitorijuma; prvi broj su kupci, a drugi stanje na računu u dinarima:

```bash
load-tests/test1.sh 2000 100000
load-tests/test1.sh 2000 200000
```

U prvom se očekuje 1250 uspešnih i 750 odbijenih plaćanja i stanje 0, a u drugom svih 2000 uspešnih. Zbir se ispisuje u
terminalu, a grafici su u `load-tests/izvestaj.html`. Scenario kupca je u `load-tests/buyer.py` i mogu da ga koriste i
ostali testovi.

## Test 2: jedan klijent preopterećuje PSP

Demo prodavnica mora da ima uključenu karticu. Kupci i napadač se pokreću odvojeno, svaki u svom
terminalu, iz korena repozitorijuma:

```powershell
$locust = "run","--rm","-v","${PWD}/load-tests:/mnt/locust","-v","${PWD}/infra/secrets:/secrets",
  "--add-host","psp.local:host-gateway","--add-host","bank.local:host-gateway","--add-host","shop.local:host-gateway",
  "-e","SECRETS_DIR=/secrets","-e","CA_CERT=/secrets/psp-core/ca_cert","-e","TEST_CARD=broj|IME PREZIME|MM/GG|CVV"
docker @locust -p 8089:8089 locustio/locust -f /mnt/locust/test2.py Buyer -u 5 --autostart
docker @locust -p 8090:8089 locustio/locust -f /mnt/locust/test2.py Flooder -u 3000 -r 1000 --processes 4 --autostart
```

Sa drugog računara umesto `host-gateway` upisati IP adresu računara na kome radi sistem. Drugom računaru su potrebni
`load-tests` i iz `infra/secrets` samo `psp-core/ca_cert` i `parking-backend/psp_hmac_key`.

Grafici su na `http://localhost:8089` (kupci) i `http://localhost:8090` (napadač).
Test kartice banka upisuje u `/tmp/test-kartice.txt` u svom kontejneru. Napad ostavlja hiljade nedovršenih
transakcija, pa posle testa baze treba obrisati (`docker compose down -v`).

## Razvoj frontenda

```bash
cd infra && docker compose up -d --build parking-db parking-backend
cd parking/frontend && npm install && npm run dev
```

Posle izmene backenda:

```bash
docker compose up -d --build parking-backend
```

## Obaveštenja o isteku parkinga

Mejlovi stižu u Mailpit, na `http://localhost:8025`, 5 minuta pre isteka sesije.

## Mobilna aplikacija banke

Pokretanje je u [`bank/mobile/README.md`](bank/mobile/README.md).
