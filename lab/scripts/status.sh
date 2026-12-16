#!/usr/bin/env bash
# Andamento de um lote do lote.sh (pode rodar enquanto ele roda).
# Uso: lab/scripts/status.sh <rotulo> [<rotulo2> ...]
RAIZ="$(cd "$(dirname "$0")/../.." && pwd)"
for r in "$@"; do
  d="$RAIZ/lab/resultados/$r"
  f="$d/resumo.csv.tmp"; [ -f "$f" ] || f="$d/resumo.csv"
  [ -f "$f" ] || { echo "$r: sem resultados"; continue; }
  total=$(cat "$d/total" 2>/dev/null || echo "?")
  awk -F, -v r="$r" -v total="$total" '
    { n++; c[$3]++; a[$1]++; v[$1]+=($3=="vitoria") }
    END {
      printf "%s: %d/%s partidas | vitórias %d (%.1f%%) derrotas %d empates %d erros %d\n", r, n, total,
        c["vitoria"], (n ? 100*c["vitoria"]/n : 0), c["derrota"], c["empate"], c["erro"]
      for (k in a) printf "   %-24s %d/%d vitórias\n", k, v[k], a[k]
    }' "$f"
done
