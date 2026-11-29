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

## Razvoj frontenda

```bash
cd infra && docker compose up -d --build parking-db parking-backend
cd parking/frontend && npm install && npm run dev
```

Posle izmene backenda:

```bash
docker compose up -d --build parking-backend
```
