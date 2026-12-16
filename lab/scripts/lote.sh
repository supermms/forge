#!/usr/bin/env bash
# Roda um lote de partidas 1v1 (Commander), uma JVM por partida, cada uma com a sua seed.
# Assim a mesma seed começa a partida no mesmo estado com qualquer jar (A/B justo).
#
# Uso: lab/scripts/lote.sh <jar> <rotulo> <deck> "<adv1> <adv2> ..." <seed_ini> <seed_fim> [paralelo] [-q]
# Ex.:  lab/scripts/lote.sh lab/bin/forge-original.jar orig Sefris_Final_2026 "Cloud_Juyce Wilson_1" 1 20 8
# Saída: lab/resultados/<rotulo>/<adv>_s<seed>.log e lab/resultados/<rotulo>/resumo.csv
set -u
RAIZ="$(cd "$(dirname "$0")/../.." && pwd)"
JAR="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
ROTULO="$2"; DECK="$3"; ADVS="$4"; S0="$5"; S1="$6"; PAR="${7:-6}"; QUIET="${8:-}"
OUT="$RAIZ/lab/resultados/$ROTULO"
mkdir -p "$OUT"
echo $(( $(echo $ADVS | wc -w) * (S1 - S0 + 1) )) > "$OUT/total"
basename "$JAR" > "$OUT/jar"
DECKS="$(cygpath -m "$RAIZ/lab/decks" 2>/dev/null || echo "$RAIZ/lab/decks")"

jogo() {
  adv="$1"; s="$2"
  log="$OUT/${adv}_s${s}.log"
  # retomada: partida já terminada não roda de novo
  grep -q "^Game Result" "$log" 2>/dev/null || (cd "$RAIZ/forge-gui" && java -Xmx2g -jar "$JAR" sim -d "$DECK.dck" "$adv.dck" -D "$DECKS" \
      -n 1 -f Commander -c 600 -s "$s" $QUIET > "$log" 2>&1)
  res=$(grep -m1 "^Game Result" "$log")
  if echo "$res" | grep -q "Draw"; then w=empate
  elif echo "$res" | grep -q "Ai(1)"; then w=vitoria
  elif echo "$res" | grep -q "Ai(2)"; then w=derrota
  else w=erro; fi
  turnos=$(grep -oE "Turn [0-9]+" "$log" | sed 's/Turn //' | sort -n | tail -1)
  echo "$adv,$s,$w,${turnos:-?}"
}
export -f jogo; export OUT RAIZ JAR DECK DECKS QUIET

for adv in $ADVS; do for s in $(seq "$S0" "$S1"); do echo "$adv $s"; done; done \
  | xargs -P "$PAR" -n 2 bash -c 'jogo "$0" "$1"' > "$OUT/resumo.csv.tmp"
sort -t, -k1,1 -k2,2n "$OUT/resumo.csv.tmp" > "$OUT/resumo.csv"; rm -f "$OUT/resumo.csv.tmp"
echo "adversario,vitorias,derrotas,empates,erros"
awk -F, '{t[$1]++; c[$1","$3]++} END {for (a in t) print a","c[a",vitoria"]+0","c[a",derrota"]+0","c[a",empate"]+0","c[a",erro"]+0}' "$OUT/resumo.csv"
