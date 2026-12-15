"""Derrotas por veneno do jogador 1: de onde vem o veneno, e se o jogador 1 bloqueava podendo.
Uso: python lab/scripts/veneno.py <pasta> [...]"""
import glob, os, re, sys
from collections import Counter

fontes, por_rodada, nao_bloq, bloq = Counter(), Counter(), Counter(), Counter()
jogos = 0
for pasta in sys.argv[1:]:
    for log in sorted(glob.glob(os.path.join(pasta, "Lurrus*.log"))):
        L = open(log, encoding="utf-8", errors="replace").read().splitlines()
        if not any("Ai(1)" in l and "10 poison" in l for l in L):
            continue
        jogos += 1
        rodada = 0
        for i, l in enumerate(L):
            m = re.match(r"Game Outcome: Turn (\d+)", l)
            if l.startswith("Turn: Turn "):
                rodada = (int(l.split()[2]) + 1) // 2
            m = re.match(r"Damage: (.+?) \(\d+\) deals (\d+) combat damage to Ai\(1\)-.*\(as poison counters\)", l)
            if m:
                fontes[m.group(1)] += int(m.group(2))
                por_rodada[rodada] += int(m.group(2))
            m = re.search(r"Ai\(1\)-.* didn't block (.+?) \(\d+\)", l)
            if m:
                nao_bloq[m.group(1)] += 1
            m = re.search(r"Ai\(1\)-.* assigned .* to block (.+?) \(\d+\)", l)
            if m:
                bloq[m.group(1)] += 1
print(f"Derrotas por veneno analisadas: {jogos}")
print("\nVeneno por fonte (total):")
for c, n in fontes.most_common(15):
    print(f"  {n:>4}  {c:<30} bloqueado {bloq[c]:>3}x / não bloqueado {nao_bloq[c]:>3}x")
print("\nVeneno por rodada (soma):", dict(sorted(por_rodada.items())))
