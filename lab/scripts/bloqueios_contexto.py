"""Bloqueios em que o comandante do jogador 1 morre sem matar o atacante: o bloqueio era necessário?
Reconstrói vida, veneno e dano de comandante do jogador 1 a partir do log e calcula se, sem esse
bloqueio, o dano que o comandante absorveu teria matado o jogador (vida, 10 venenos ou 21 de comandante).
Uso: python lab/scripts/bloqueios_contexto.py "<comandante>" <pasta_decks> <pasta> [...]"""
import glob, os, re, sys
from collections import Counter, defaultdict

nome, decks = sys.argv[1], sys.argv[2]
comandantes = set()
for d in glob.glob(os.path.join(decks, "*.dck")):
    sec = None
    for l in open(d, encoding="utf-8", errors="replace"):
        l = l.strip()
        if l.startswith("["):
            sec = l
        elif sec == "[Commander]" and l:
            comandantes.add(l.split(" ", 1)[1])

P1 = "Ai(1)-"
vida_re = re.compile(r"^Life: Life: Ai\(1\)-.*? (-?\d+) > (-?\d+)")
veneno_re = re.compile(r"^Damage: Ai\(1\)-.* receives (\d+) poison")
dano_p1 = re.compile(r"^Damage: (.+?) \((\d+)\) deals (\d+) combat damage to Ai\(1\)-")
bloq = re.compile(r"Ai\(1\)-.* assigned (.*) to block (.+?) \((\d+)\)\.")

res, casos = Counter(), []
for pasta in sys.argv[3:]:
    for log in sorted(glob.glob(os.path.join(pasta, "*.log"))):
        L = open(log, encoding="utf-8", errors="replace").read().splitlines()
        vida, veneno, cmd = 40, 0, defaultdict(int)
        turno = 0
        for i, l in enumerate(L):
            if l.startswith("Turn: Turn "):
                turno = int(l.split()[2])
            m = vida_re.match(l)
            if m:
                vida = int(m.group(2))
            m = veneno_re.match(l)
            if m:
                veneno += int(m.group(1))
            m = dano_p1.match(l)
            if m and m.group(1) in comandantes:
                cmd[m.group(1)] += int(m.group(3))
            m = bloq.search(l)
            if not m or nome not in m.group(1):
                continue
            atacante, aid = m.group(2), m.group(3)
            grupo = m.group(1).count("(") > 1
            # simula o resto do combate a partir deste ponto
            v, p, c = vida, veneno, cmd[atacante]
            absorvido, infect, morreu, matou = 0, False, False, False
            for x in L[i + 1:i + 60]:
                if x.startswith("Phase:") and ("End of Combat" in x or "Main phase, postcombat" in x):
                    break
                mv = vida_re.match(x)
                if mv:
                    v = int(mv.group(2))
                mp = veneno_re.match(x)
                if mp:
                    p += int(mp.group(1))
                md = dano_p1.match(x)
                if md and md.group(1) == atacante:
                    c += int(md.group(3))
                if x.startswith(f"Damage: {atacante} ({aid}) deals") and nome in x.split(" deals ", 1)[1]:
                    absorvido += int(re.search(r"deals (\d+)", x).group(1))
                if f"{atacante} ({aid})" in x and "poison" in x:
                    infect = True
                if re.search(re.escape(nome) + r" \(\d+\) was put into", x):
                    morreu = True
                if f"{atacante} ({aid}) was put into" in x:
                    matou = True
            if not morreu or matou:
                continue
            if grupo:
                absorvido = absorvido  # dividido entre bloqueadores: conta só o que foi no comandante
            motivo = []
            if infect and p + absorvido >= 10:
                motivo.append("veneno letal")
            if not infect and v - absorvido <= 0:
                motivo.append("vida letal")
            if atacante in comandantes and c + absorvido >= 21:
                motivo.append("dano de comandante letal")
            classe = "necessario" if motivo else "desnecessario"
            res[classe] += 1
            casos.append((classe, os.path.basename(log), i + 1, turno, atacante, absorvido, v, p, c,
                          ",".join(motivo), grupo))

print(f"Bloqueios em que {nome} morreu sem matar o atacante: {len(casos)}")
for k, n in res.most_common():
    print(f"  {k:<14} {n}")
print("\nclasse         log:linha                         T  atacante                       absorveu vida_depois venenos cmd")
for c in sorted(casos):
    print(f"{c[0]:<14} {c[1] + ':' + str(c[2]):<33} {c[3]:>2}  {c[4][:30]:<30} {c[5]:>4} {c[6]:>9} {c[7]:>7} {c[8]:>4}  {c[9]}{' (grupo)' if c[10] else ''}")
