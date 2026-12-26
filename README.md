# sep-parking-system

## Potrebno

JDK 21+, Node 20.19+, Docker sa Compose pluginom, `mkcert`.

## Prvo pokretanje

```bash
mkcert -install
infra/generate-secrets.sh
infra/certs/make-certs.sh
cp infra/.env.example infra/.env
echo "127.0.0.1 parking.local psp.local bank.local" | sudo tee -a /etc/hosts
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
`infra/secrets/psp-core/admin_initial_password` i menja se pri prvoj prijavi. Prodavac parkinga
(`PARKING-NS-01`) i plug-inovi `CARD` i `QR` upisuju se pri prvom pokretanju psp-core-a; `QR` je
isključen dok plug-in ne bude spreman i uključuje se u portalu klijenta.

## Razvoj frontenda

```bash
cd infra && docker compose up -d --build parking-db parking-backend
cd parking/frontend && npm install && npm run dev
```

Posle izmene backenda:

```bash
docker compose up -d --build parking-backend
```

## Mobilna aplikacija banke

Pokretanje je u [`bank/mobile/README.md`](bank/mobile/README.md).
