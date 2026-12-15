"""Compara dois braços A/B formados por várias pastas do lote.sh (une os resumo.csv de cada braço).
Só entram as partidas (adversário, seed) presentes nos dois braços.
Uso: python lab/scripts/compara_multi.py <pastaA1> [pastaA2 ...] -- <pastaB1> [pastaB2 ...]"""
import csv, math, os, sys
from collections import Counter


def wilson(v, n, z=1.96):
    if n == 0:
        return 0, 0
    p = v / n
    d = 1 + z * z / n
    c = (p + z * z / (2 * n)) / d
    m = z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / d
    return c - m, c + m


def braco(pastas):
    r = {}
    for p in pastas:
        with open(os.path.join(p, "resumo.csv")) as f:
            for row in csv.reader(f):
                r[(row[0], int(row[1]))] = row[2]
    return r


i = sys.argv.index("--")
A, B = braco(sys.argv[1:i]), braco(sys.argv[i + 1:])
ks = sorted(set(A) & set(B))
print(f"{'adversário':<22}{'original':>18}{'corrigida':>18}   pares discordantes (só A / só B)   p")
for adv in sorted({k[0] for k in ks}) + ["TOTAL"]:
    sel = [k for k in ks if adv == "TOTAL" or k[0] == adv]
    n = len(sel)
    va = sum(A[k] == "vitoria" for k in sel)
    vb = sum(B[k] == "vitoria" for k in sel)
    sa = sum(A[k] == "vitoria" and B[k] != "vitoria" for k in sel)
    sb = sum(B[k] == "vitoria" and A[k] != "vitoria" for k in sel)
    m, k = sa + sb, min(sa, sb)
    p = min(1.0, 2 * sum(math.comb(m, j) for j in range(k + 1)) / 2 ** m) if m else 1.0
    la, ha = wilson(va, n)
    lb, hb = wilson(vb, n)
    print(f"{adv:<22}{va:>4}/{n} {100 * va / n:4.1f}% [{100 * la:2.0f}-{100 * ha:2.0f}]"
          f"{vb:>4}/{n} {100 * vb / n:4.1f}% [{100 * lb:2.0f}-{100 * hb:2.0f}]   {sa:>4} / {sb:<4}{p:>22.3f}")
empA = Counter(A[k] for k in ks)["empate"]
empB = Counter(B[k] for k in ks)["empate"]
print(f"\nEmpates (timeout): original {empA}, corrigida {empB}")
