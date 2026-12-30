#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1

BUYERS="${1:-2000}"
BALANCE_RSD="${2:-100000}"
ACCOUNT=265000000000000298
NAME=locust-test1
REPORT=load-tests/izvestaj

compose() { docker compose -f infra/docker-compose.yml "$@"; }
bank_sql() { compose exec -T bank-db psql -U postgres -d bank_db -At -c "$1"; }

CARD="$(compose exec -T bank-backend cat /tmp/test-kartice.txt | tr -d '\r' | sed -n '1p' \
  | sed -E 's/^(.*[^ ])  ([0-9]{16})  ([0-9]{2}\/[0-9]{2})  CVV ([0-9]{3}).*$/\2|\1|\3|\4/')"

echo "Kupaca: $BUYERS, stanje na računu: $BALANCE_RSD RSD"
bank_sql "update account set available = ${BALANCE_RSD}00 where account_number = '$ACCOUNT'"

docker rm -f "$NAME" >/dev/null 2>&1 || true
docker create --name "$NAME" --network sep_parking-net \
  -v "$(pwd -W 2>/dev/null || pwd)/load-tests:/mnt/locust" \
  -e PYTHONDONTWRITEBYTECODE=1 -e "TEST_CARD=$CARD" \
  -e PARKING_WEB=https://parking-frontend:5173 \
  -e PSP_WEB=https://psp-frontend:5174 \
  -e BANK_WEB=https://bank-frontend:5175 \
  locustio/locust -f /mnt/locust/test1.py --headless --only-summary \
  -u "$BUYERS" -r 20 --html /mnt/locust/izvestaj.html >/dev/null
docker network connect sep_psp-net "$NAME"
docker network connect sep_bank-net "$NAME"
STARTED="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
docker start "$NAME" >/dev/null

{
  docker info --format 'CPU {{.NCPU}} MEM {{.MemTotal}}'
  while [ "$(docker inspect -f '{{.State.Running}}' "$NAME")" = "true" ]; do
    date +%H:%M:%S
    docker stats --no-stream --format '{{.Name}} {{.CPUPerc}} {{.MemUsage}}'
    sleep 1
  done
} > "$REPORT-resursi.log" 2>&1 &

docker logs -f "$NAME" 2>&1 | tee "$REPORT.log"
wait
compose logs --no-color --since "$STARTED" 2>&1 | grep -E 'WARN|ERROR|error|Exception' | tail -n 400 > "$REPORT-greske.log" || true
docker rm "$NAME" >/dev/null

echo "Stanje na računu posle testa: $(bank_sql "select available / 100.0 from account where account_number = '$ACCOUNT'") RSD"
echo "Grafici: load-tests/izvestaj.html"
