#!/usr/bin/env bash
set -euo pipefail

query=$(cat <<'SPARQL'
PREFIX wd: <http://www.wikidata.org/entity/>
PREFIX wdt: <http://www.wikidata.org/prop/direct/>
PREFIX xsd: <http://www.w3.org/2001/XMLSchema#>
PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
SELECT ?film (MIN(?releaseDate) AS ?firstReleaseDate)
WHERE {
  VALUES ?wantedGenreLabel { "drama film"@en }
  ?wantedGenre rdfs:label ?wantedGenreLabel.
  ?film wdt:P136 ?wantedGenre.
  ?film wdt:P31 wd:Q11424; wdt:P577 ?releaseDate.
  FILTER(
    ?releaseDate >= "2000-01-01T00:00:00Z"^^xsd:dateTime &&
    ?releaseDate < "2027-01-01T00:00:00Z"^^xsd:dateTime
  )
}
GROUP BY ?film
ORDER BY DESC(?firstReleaseDate)
LIMIT 3
SPARQL
)

response=$(curl --fail-with-body --silent --show-error \
  --max-time 60 --retry 1 --retry-delay 3 \
  -X POST \
  -H "User-Agent: Alfred-CI/1.0 (https://github.com/ferdinandofiorentino93-svg/Analisi-Film)" \
  -H "Accept: application/sparql-results+json" \
  --data-urlencode "query=$query" \
  "https://query-next.wikidata.org/sparql?format=json")

echo "$response" | jq -e '
  (.results.bindings | type == "array") and
  (.results.bindings | length > 0) and
  (.results.bindings[0].film.value | type == "string") and
  (.results.bindings[0].firstReleaseDate.value | type == "string")
' >/dev/null

ids=$(echo "$response" | jq -r '[.results.bindings[].film.value | split("/")[-1]] | unique | join("|")')
metadata=$(curl --fail-with-body --silent --show-error \
  --max-time 30 --retry 1 --retry-delay 2 \
  -G "https://www.wikidata.org/w/api.php" \
  -H "User-Agent: Alfred-CI/1.0 (https://github.com/ferdinandofiorentino-svg/Analisi-Film)" \
  --data-urlencode "action=wbgetentities" \
  --data-urlencode "ids=$ids" \
  --data-urlencode "props=labels|descriptions|claims|sitelinks" \
  --data-urlencode "languages=it|en" \
  --data-urlencode "sitefilter=itwiki|enwiki" \
  --data-urlencode "format=json")

echo "$metadata" | jq -e '
  (.entities | type == "object") and
  (.entities | length > 0) and
  ([.entities[] | .labels | type == "object"] | all)
' >/dev/null

echo "Wikidata v2 recommendation query and Entity API enrichment both returned records."
