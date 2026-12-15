"""Compara dois lotes do lote.sh (mesmas seeds): taxa de vitória com IC de Wilson 95%,
pares discordantes e uso de masmorras pela Sefris.
Uso: python lab/scripts/compara.py lab/resultados/<lote_A> lab/resultados/<lote_B>"""
import csv, glob, math, os, re, sys
from collections import Counter

ENTRADAS = {"Cave Entrance": "Lost Mine", "Trapped Entry": "Tomb", "Yawning Portal": "Mad Mage"}


def wilson(v, n, z=1.96):
    if n == 0:
        return 0, 0
    p = v / n
    d = 1 + z * z / n
    c = (p + z * z / (2 * n)) / d
    m = z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / d
    return c - m, c + m


def carrega(pasta):
    with open(os.path.join(pasta, "resumo.csv")) as f:
        return {(r[0], int(r[1])): r[2] for r in csv.reader(f)}


def masmorras(pasta):
    ent, comp, salas = Counter(), 0, Counter()
    for log in glob.glob(os.path.join(pasta, "*.log")):
        txt = open(log, encoding="utf-8", errors="replace").read()
        for sala in re.findall(r"\[Room: ([^\]]+)\]", txt):
            salas[sala] += 1
            if sala in ENTRADAS:
                ent[ENTRADAS[sala]] += 1
        comp += txt.count("Resolve Stack: Create Undead")
    return ent, comp, salas


def main(a, b):
    ra, rb = carrega(a), carrega(b)
    chaves = sorted(set(ra) & set(rb))
    print(f"{'lote':<12}{'advers.':<22}{'V':>4}{'D':>4}{'E':>4}{'n':>5}   taxa   IC95%")
    for nome, r in ((os.path.basename(a), ra), (os.path.basename(b), rb)):
        for adv in sorted({k[0] for k in chaves}) + ["TOTAL"]:
            ks = [k for k in chaves if adv == "TOTAL" or k[0] == adv]
            c = Counter(r[k] for k in ks)
            n = len(ks)
            lo, hi = wilson(c["vitoria"], n)
            print(f"{nome:<12}{adv:<22}{c['vitoria']:>4}{c['derrota']:>4}{c['empate']:>4}{n:>5}  "
                  f"{100 * c['vitoria'] / n:5.1f}%  [{100 * lo:4.1f}-{100 * hi:4.1f}]")
    so_a = sum(1 for k in chaves if ra[k] == "vitoria" and rb[k] != "vitoria")
    so_b = sum(1 for k in chaves if rb[k] == "vitoria" and ra[k] != "vitoria")
    iguais = sum(1 for k in chaves if ra[k] == rb[k])
    print(f"\nPares (mesma seed): resultado igual {iguais}/{len(chaves)}; "
          f"só {os.path.basename(a)} venceu {so_a}; só {os.path.basename(b)} venceu {so_b}")
    if so_a + so_b:
        # teste do sinal (McNemar exato), bicaudal
        n, k = so_a + so_b, min(so_a, so_b)
        p = min(1.0, 2 * sum(math.comb(n, i) for i in range(k + 1)) / 2 ** n)
        print(f"Teste do sinal nos pares discordantes: p = {p:.3f}")
    for pasta in (a, b):
        ent, comp, salas = masmorras(pasta)
        print(f"\n{os.path.basename(pasta)}: masmorras entradas {dict(ent)}; completadas {comp}")
        print("  salas:", ", ".join(f"{s} {n}" for s, n in salas.most_common()))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
