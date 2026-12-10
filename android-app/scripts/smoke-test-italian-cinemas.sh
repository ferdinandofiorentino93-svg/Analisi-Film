#!/usr/bin/env bash
set -euo pipefail

uci='https://myuci---uci-backend-production-nfluwp7wga-oc.a.run.app/api/theatres'
space='https://www.thespacecinema.it/api/microservice/showings/cinemas'

uci_json=$(curl --fail-with-body --silent --show-error --max-time 25 \
  -H 'Accept: application/json' \
  -H 'Referer: https://ucicinemas.it/' \
  -H 'User-Agent: Mozilla/5.0 (Linux; Android 14) Alfred/0.13.8' \
  "$uci")

space_json=$(curl --fail-with-body --silent --show-error --max-time 25 \
  -H 'Accept: application/json' \
  -H 'Referer: https://www.thespacecinema.it/' \
  -H 'User-Agent: Mozilla/5.0 (Linux; Android 14) Alfred/0.13.8' \
  "$space")

echo "$uci_json" | jq -e '
  (type == "array" and length > 0) or
  (.theatres | type == "array" and length > 0) or
  (.data | type == "array" and length > 0)
' >/dev/null

echo "$space_json" | jq -e '
  (.result | type == "array" and length > 0) or
  (.cinemas | type == "array" and length > 0)
' >/dev/null

echo "UCI catalogue top-level keys: $(echo "$uci_json" | jq -c 'if type == "object" then keys else ["array"] end')"
echo "The Space catalogue top-level keys: $(echo "$space_json" | jq -c 'keys')"

# Print a small, sanitized sample so schema changes are visible in Actions logs.
echo "UCI first theatre sample:"
echo "$uci_json" | jq -c 'if type == "array" then .[0] else (.theatres[0] // .data[0]) end | {id,slug,name,city,fullName,latitude,longitude}'
echo "The Space first cinema sample:"
echo "$space_json" | jq -c '(.result // .cinemas)[0] | if has("cinemas") then .cinemas[0] else . end | {cinemaId,cinemaName,fullName,city}'
