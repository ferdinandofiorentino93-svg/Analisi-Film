#!/usr/bin/env bash
set -euo pipefail

query=$(cat <<'SPARQL'
PREFIX wd: <http://www.wikidata.org/entity/>
PREFIX wdt: <http://www.wikidata.org/prop/direct/>
PREFIX bd: <http://www.bigdata.com/rdf#>
PREFIX wikibase: <http://wikiba.se/ontology#>
PREFIX schema: <http://schema.org/>
PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
SELECT ?film ?filmLabel
       (MIN(?releaseDate) AS ?firstReleaseDate)
       (SAMPLE(?runtime) AS ?sampleRuntime)
       (GROUP_CONCAT(DISTINCT ?genreLabel; SEPARATOR="; ") AS ?genres)
       (SAMPLE(?countryLabel) AS ?sampleCountry)
       (SAMPLE(?directorLabel) AS ?sampleDirector)
       (SAMPLE(?description) AS ?sampleDescription)
       (SAMPLE(?sitelinks) AS ?siteLinkCount)
WHERE {
  ?film wdt:P31 wd:Q11424; wdt:P577 ?releaseDate.
  OPTIONAL { ?film wdt:P2047 ?runtime. }
  OPTIONAL { ?film wdt:P136 ?genre. }
  OPTIONAL { ?film wdt:P495 ?country. }
  OPTIONAL { ?film wdt:P57 ?director. }
  OPTIONAL {
    ?film schema:description ?description.
    FILTER(LANG(?description) = "it" || LANG(?description) = "en")
  }
  ?film wikibase:sitelinks ?sitelinks.
  SERVICE wikibase:label { bd:serviceParam wikibase:language "it,en". }
  FILTER(YEAR(?releaseDate) >= 2000 && YEAR(?releaseDate) <= 2026)
  FILTER EXISTS {
    ?film wdt:P136 ?wantedGenre.
    ?wantedGenre rdfs:label ?wantedGenreLabel.
    FILTER(
      LANG(?wantedGenreLabel) = "en" &&
      LCASE(STR(?wantedGenreLabel)) IN ("drama film")
    )
  }
}
GROUP BY ?film ?filmLabel
ORDER BY DESC(?firstReleaseDate) DESC(?siteLinkCount)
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
  (.results.bindings[0].firstReleaseDate.value | type == "string") and
  (.results.bindings[0].siteLinkCount.value | type == "string")
' >/dev/null

echo "Wikidata v2 accepted the recommendation query and returned film records."
