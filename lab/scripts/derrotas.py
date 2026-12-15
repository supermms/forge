"""Derrotas do jogador 1 nos logs do lote.sh: motivo, rodada, e o que ele fez com a remoção.
Uso: python lab/scripts/derrotas.py <pasta_decks> <pasta> [...]"""
import glob, os, re, sys
from collections import Counter, defaultdict

decks = sys.argv[1]
cmdrs = set()
for d in glob.glob(os.path.join(decks, "*.dck")):
    sec = None
    for l in open(d, encoding="utf-8", errors="replace"):
        l = l.strip()
        if l.startswith("["):
            sec = l
        elif sec == "[Commander]" and l:
            cmdrs.add(l.split(" ", 1)[1])

REMOCAO = ["Path to Exile", "Swords to Plowshares", "Ravenous Chupacabra", "An Offer You Can't Refuse",
           "Angel of Sanctions", "Angel of Serenity", "Angel of Despair", "Noxious Gearhulk", "Hagra Mauling",
           "Puppeteer Clique", "Plaguecrafter", "Fleshbag Marauder", "Accursed Marauder", "Victimize",
           "Cataclysmic Gearhulk", "Nevinyrral, Urborg Tyrant", "Singularity Rupture", "Ondu Inversion",
           "Ashen Rider", "Diluvian Primordial", "Counterspell", "Arcane Denial", "Dusk Mangler", "Doomed Necromancer"]
motivo, por_adv = Counter(), defaultdict(Counter)
alvos_rem, rodadas = Counter(), defaultdict(list)
for pasta in sys.argv[2:]:
    for log in sorted(glob.glob(os.path.join(pasta, "*.log"))):
        txt = open(log, encoding="utf-8", errors="replace").read()
        m = re.search(r"Game Outcome: Ai\(1\)-.*? has lost (.*)", txt)
        if not m:
            continue
        r = m.group(1)
        r = "veneno" if "poison" in r else "comandante" if "generals" in r else "vida"
        adv = os.path.basename(log).rsplit("_s", 1)[0]
        motivo[r] += 1
        por_adv[adv][r] += 1
        t = re.search(r"Game Outcome: Turn (\d+)", txt)
        rodadas[r].append(int(t.group(1)) if t else 0)
        if r == "comandante":
            for c in re.findall(r"Ai\(1\)-[^\n]*? cast (" + "|".join(map(re.escape, REMOCAO)) + r")( targeting \[([^\]]*)\])?", txt):
                alvo = re.sub(r" \(\d+\)", "", c[2]) if c[2] else "-"
                alvos_rem[(c[0], "COMANDANTE" if any(x in alvo for x in cmdrs) else alvo)] += 1
print("Derrotas por motivo:", dict(motivo))
for r, v in rodadas.items():
    print(f"  {r:<11} rodada média {sum(v) / len(v):.1f}  (min {min(v)}, max {max(v)})")
print("\nPor adversário:")
for a, c in por_adv.items():
    print(f"  {a:<22} {dict(c)}")
print("\nRemoção/contramágica da Sefris nas derrotas por dano de comandante (carta, alvo):")
for (c, a), n in alvos_rem.most_common(40):
    print(f"  {n:>3}  {c:<28} -> {a}")
