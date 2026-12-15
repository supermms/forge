"""Bloqueios do comandante do jogador 1: em quantos ele morre sem matar o atacante.
Uso: python lab/scripts/bloqueios_comandante.py "<nome do comandante>" <pasta> [...]"""
import glob, os, re, sys
from collections import Counter

nome = sys.argv[1]
bloq = re.compile(r"assigned (.*) to block (.+?) \((\d+)\)\.")
res, exemplos = Counter(), []
for pasta in sys.argv[2:]:
    for log in glob.glob(os.path.join(pasta, "*.log")):
        L = open(log, encoding="utf-8", errors="replace").read().splitlines()
        for i, l in enumerate(L):
            m = bloq.search(l)
            if not m or nome not in m.group(1):
                continue
            atacante = f"{m.group(2)} ({m.group(3)})"
            janela = []
            for x in L[i + 1:i + 40]:
                if x.startswith("Phase:") and "End of Combat" in x:
                    break
                janela.append(x)
            j = "\n".join(janela)
            morreu = re.search(re.escape(nome) + r" \(\d+\) was put into", j) is not None
            matou = (atacante + " was put into") in j
            junto = "sozinho" if m.group(1).count("(") == 1 else "em grupo"
            k = ("morreu" if morreu else "viveu", "matou atacante" if matou else "atacante vivo", junto)
            res[k] += 1
            if morreu and not matou:
                exemplos.append(f"{os.path.basename(log)}:{i + 1}  {atacante}")
print(f"Bloqueios de {nome}: {sum(res.values())}")
for k, n in res.most_common():
    print(f"  {n:>4}  {' / '.join(k)}")
print("\nMorreu sem matar o atacante (exemplos):")
for e in exemplos[:15]:
    print("  " + e)
