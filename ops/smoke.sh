#!/usr/bin/env bash
# End-to-end check of the running system through the API gateway: login, catalogue, check-out and
# check-in, and the event of the return in the audit log. Used by .github/workflows/e2e.yml.
set -euo pipefail
API="${API:-http://localhost:8080}"

post() { curl -fsS -X POST "$API$1" -H 'Content-Type: application/json' -H "Authorization: Bearer ${TOKEN:-}" -d "$2"; }
get() { curl -fsS "$API$1" -H "Authorization: Bearer $TOKEN"; }

TOKEN=$(post /api/auth/login '{"login":"lada.centrum@kadr.pl","password":"Cinerent2026!"}' | jq -r .token)
echo "login: OK"

get '/api/catalog/movies?q=incepcja' | jq -e 'length > 0' > /dev/null
echo "catalog-service: OK"

CUSTOMER=$(get /api/customers/by-card/K100020 | jq -r .customer.customerId)
echo "customer-service: OK (customer $CUSTOMER)"

post /api/rentals "{\"customerId\":$CUSTOMER,\"barcodes\":[\"KDR10011\"]}" | jq -e '.items | length == 1' > /dev/null
echo "rental-service, check-out: OK"
post /api/returns '{"barcode":"KDR10011","damaged":false}' | jq -e '.lateFee == 0' > /dev/null
echo "rental-service, check-in: OK"

docker compose exec -T kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:9092 \
  --topic audit.events --from-beginning --timeout-ms 30000 2>/dev/null | grep -q '"CopyReturned"'
echo "audit-service: OK (CopyReturned in audit.events)"
