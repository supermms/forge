"""Classifica nos logs do lote.sh como o comandante do jogador 1 sai do campo.
Uso: python lab/scripts/mortes_comandante.py "<nome do comandante>" <pasta> [<pasta> ...]"""
import glob, os, re, sys
from collections import Counter

nome = sys.argv[1]
saida = re.compile(re.escape(nome) + r" \((\d+)\) was put into (Graveyard|Exile|Hand|Library) from Battlefield")
causas, por_carta, exemplos = Counter(), Counter(), {}
for pasta in sys.argv[2:]:
    for log in glob.glob(os.path.join(pasta, "*.log")):
        linhas = open(log, encoding="utf-8", errors="replace").read().splitlines()
        for i, l in enumerate(linhas):
            m = saida.search(l)
            if not m:
                continue
            causa, carta = "desconhecida", "?"
            for j in range(i - 1, max(0, i - 25), -1):
                a = linhas[j]
                if a.startswith("Damage:") and nome in a.split(" deals ")[-1]:
                    carta = a.split("Damage: ")[1].split(" (")[0]
                    causa = "combate" if "combat" in a or any("Combat Damage" in x or "Combat:" in x for x in linhas[max(0, j - 15):j]) else "dano"
                    break
                if a.startswith("Resolve Stack:"):
                    carta = a.split("Resolve Stack: ")[1].split(" (")[0].split(" - ")[0][:40]
                    if nome in a:
                        causa = "remocao_alvo"
                    elif re.search(r"(each|all) (creature|nonland|permanent)|sacrifices|Destroy all|Exile all", a, re.I):
                        causa = "remocao_massa_ou_sacrificio"
                    else:
                        causa = "efeito_sem_alvo"
                    break
                if "sacrifice" in a.lower() and nome in a:
                    causa, carta = "sacrificio", a[:40]
                    break
            causas[(causa, m.group(2))] += 1
            por_carta[carta] += 1
            exemplos.setdefault(carta, f"{os.path.basename(log)}:{i + 1}")
total = sum(causas.values())
print(f"Saídas de {nome} do campo: {total}")
for (c, z), n in causas.most_common():
    print(f"  {c:<30} -> {z:<9} {n:>4}")
print("\nCausas por carta (top 25):")
for c, n in por_carta.most_common(25):
    print(f"  {n:>4}  {c}   ex.: {exemplos[c]}")
