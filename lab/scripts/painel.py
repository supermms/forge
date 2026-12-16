"""Gera lab/resultados/painel.html com as estatísticas das partidas simuladas.

Lê os logs de cada pasta de lab/resultados (partidas em andamento contam assim que terminam)
e o arquivo `jar` que o lote.sh grava em cada pasta. Por padrão o painel mostra só a IA mais
recente (o jar mais novo de lab/bin); dá para trocar o jar no próprio painel.
Uso: python lab/scripts/painel.py
"""
import glob, json, os, re

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(RAIZ, "resultados")
BIN = os.path.join(RAIZ, "bin")

CAB = re.compile(r"^Ai\(1\)-(.+) vs Ai\(2\)-(.+) - one game of \w+ seed (\d+)")
TURNO = re.compile(r"^Game Outcome: Turn (\d+)")


def partidas():
    for pasta in sorted(glob.glob(os.path.join(RES, "*"))):
        if not os.path.isdir(pasta):
            continue
        fj = os.path.join(pasta, "jar")
        jar = open(fj).read().strip() if os.path.exists(fj) else "desconhecido"
        for log in glob.glob(os.path.join(pasta, "*.log")):
            d1 = d2 = seed = res = turno = None
            with open(log, encoding="utf-8", errors="replace") as f:
                for l in f:
                    if d1 is None:
                        m = CAB.match(l)
                        if m:
                            d1, d2, seed = m.group(1), m.group(2), int(m.group(3))
                            continue
                    m = TURNO.match(l)
                    if m:
                        turno = int(m.group(1))
                    if l.startswith("Game Result"):
                        res = "empate" if "Draw" in l else ("v" if "Ai(1)" in l else "d")
            if d1 and res:
                yield {"lote": os.path.basename(pasta), "jar": jar, "deck": d1, "adv": d2,
                       "seed": seed, "res": res, "turno": turno}


def main():
    dados = list(partidas())
    jars = sorted(glob.glob(os.path.join(BIN, "*.jar")), key=os.path.getmtime, reverse=True)
    ordem = [os.path.basename(j) for j in jars]
    usados = sorted({p["jar"] for p in dados}, key=lambda j: ordem.index(j) if j in ordem else 999)
    padrao = next((j for j in ordem if j in usados), usados[0] if usados else "")
    html = MODELO.replace("__DADOS__", json.dumps(dados)).replace("__JARS__", json.dumps(usados)) \
        .replace("__PADRAO__", json.dumps(padrao))
    out = os.path.join(RES, "painel.html")
    with open(out, "w", encoding="utf-8") as f:
        f.write(html)
    print(f"{len(dados)} partidas; IA padrão: {padrao}; painel: {out}")


MODELO = r"""<!DOCTYPE html>
<html lang="pt-BR"><head><meta charset="utf-8"><title>Painel do laboratório Forge</title>
<style>
:root{--bg:#f7f7f5;--fg:#1d1d1b;--mut:#6b6b66;--line:#deded8;--card:#fff}
@media (prefers-color-scheme:dark){:root{--bg:#161615;--fg:#ecece8;--mut:#9a9a94;--line:#333330;--card:#1f1f1d}}
body{font:14px/1.45 system-ui,sans-serif;background:var(--bg);color:var(--fg);margin:0;padding:24px 32px}
h1{font-size:20px;margin:0 0 4px}h2{font-size:15px;margin:28px 0 8px}
.mut{color:var(--mut)}select{font:inherit;padding:4px 6px;margin-left:6px}
.kpis{display:flex;gap:12px;flex-wrap:wrap;margin:16px 0}
.kpi{background:var(--card);border:1px solid var(--line);border-radius:8px;padding:10px 14px;min-width:150px}
.kpi b{display:block;font-size:20px}
table{border-collapse:collapse;background:var(--card);border:1px solid var(--line)}
th,td{padding:6px 10px;border-bottom:1px solid var(--line);text-align:right;white-space:nowrap}
th:first-child,td:first-child{text-align:left}th{font-weight:600;font-size:12px;color:var(--mut)}
td.c{text-align:center;min-width:92px}.ic{font-size:11px;color:var(--mut);display:block}
.bar{display:inline-block;height:8px;border-radius:2px;background:#3b7dd8;vertical-align:middle}
.leg{font-size:12px;margin-top:6px}
</style></head><body>
<h1>Painel do laboratório Forge</h1>
<div class="mut">Commander 1v1, 40 de vida. Taxa de vitória do deck da linha contra o da coluna, com IC 95% (Wilson). Gerado por lab/scripts/painel.py.</div>
<div style="margin-top:14px">IA (jar):<select id="jar"></select>
<label style="margin-left:16px"><input type="checkbox" id="esp"> espelhar (contar cada partida para os dois decks)</label></div>
<div class="kpis" id="kpis"></div>
<h2>Matriz de confrontos</h2><div id="mat"></div>
<div class="leg mut">Célula: vitórias/partidas da linha. Cor: verde = linha vence, vermelho = perde. Poucas partidas (&lt;30) = indicativo.</div>
<h2>Por deck</h2><div id="decks"></div>
<h2>Lotes incluídos</h2><div id="lotes"></div>
<script>
const D=__DADOS__, JARS=__JARS__, PAD=__PADRAO__;
const sel=document.getElementById('jar');
JARS.forEach(j=>{const o=document.createElement('option');o.value=o.textContent=j;if(j===PAD)o.selected=true;sel.appendChild(o)});
function wil(v,n){if(!n)return[0,0];const z=1.96,p=v/n,d=1+z*z/n,c=(p+z*z/(2*n))/d,m=z*Math.sqrt(p*(1-p)/n+z*z/(4*n*n))/d;return[c-m,c+m]}
const pct=x=>(100*x).toFixed(0)+'%';
function cor(p){const a=Math.abs(p-.5)*1.6;return p>=.5?`rgba(46,160,90,${a})`:`rgba(210,70,60,${a})`}
function render(){
  const jar=sel.value, esp=document.getElementById('esp').checked;
  let P=D.filter(p=>p.jar===jar);
  const lotes=[...new Set(P.map(p=>p.lote))].sort();
  let R=P.map(p=>({deck:p.deck,adv:p.adv,res:p.res,turno:p.turno}));
  if(esp)R=R.concat(P.map(p=>({deck:p.adv,adv:p.deck,res:p.res==='v'?'d':p.res==='d'?'v':p.res,turno:p.turno})));
  const decks=[...new Set(R.map(r=>r.deck))].sort(), advs=[...new Set(R.map(r=>r.adv))].sort();
  const emp=P.filter(p=>p.res==='empate').length, tm=P.reduce((s,p)=>s+(p.turno||0),0)/(P.length||1);
  document.getElementById('kpis').innerHTML=
    `<div class="kpi"><span class="mut">Partidas</span><b>${P.length}</b></div>`+
    `<div class="kpi"><span class="mut">Lotes</span><b>${lotes.length}</b></div>`+
    `<div class="kpi"><span class="mut">Empates (tempo)</span><b>${emp}</b></div>`+
    `<div class="kpi"><span class="mut">Turno médio de fim</span><b>${tm.toFixed(1)}</b></div>`;
  let h='<table><tr><th>deck \\ adversário</th>'+advs.map(a=>`<th>${a}</th>`).join('')+'<th>total</th></tr>';
  decks.forEach(d=>{h+=`<tr><td>${d}</td>`;
    advs.forEach(a=>{const s=R.filter(r=>r.deck===d&&r.adv===a);if(!s.length){h+='<td class="c mut">–</td>';return}
      const v=s.filter(r=>r.res==='v').length,n=s.length,[lo,hi]=wil(v,n);
      h+=`<td class="c" style="background:${cor(v/n)}" title="IC ${pct(lo)}–${pct(hi)}">${v}/${n} ${pct(v/n)}<span class="ic">${pct(lo)}–${pct(hi)}</span></td>`});
    const s=R.filter(r=>r.deck===d),v=s.filter(r=>r.res==='v').length,[lo,hi]=wil(v,s.length);
    h+=`<td class="c"><b>${v}/${s.length} ${pct(v/s.length)}</b><span class="ic">${pct(lo)}–${pct(hi)}</span></td></tr>`});
  document.getElementById('mat').innerHTML=h+'</table>';
  let t='<table><tr><th>deck</th><th>partidas</th><th>vitórias</th><th>taxa</th><th>IC 95%</th><th></th><th>turno médio (vitórias)</th><th>turno médio (derrotas)</th></tr>';
  decks.map(d=>{const s=R.filter(r=>r.deck===d),v=s.filter(r=>r.res==='v');return{d,s,v,p:v.length/s.length}})
   .sort((a,b)=>b.p-a.p).forEach(({d,s,v,p})=>{const[lo,hi]=wil(v.length,s.length),dl=s.filter(r=>r.res==='d');
    const m=a=>a.length?(a.reduce((x,r)=>x+(r.turno||0),0)/a.length).toFixed(1):'–';
    t+=`<tr><td>${d}</td><td>${s.length}</td><td>${v.length}</td><td>${pct(p)}</td><td>${pct(lo)}–${pct(hi)}</td><td style="text-align:left"><span class="bar" style="width:${Math.round(p*160)}px"></span></td><td>${m(v)}</td><td>${m(dl)}</td></tr>`});
  document.getElementById('decks').innerHTML=t+'</table>';
  let l='<table><tr><th>lote</th><th>deck</th><th>adversários</th><th>partidas</th><th>seeds</th></tr>';
  lotes.forEach(lo=>{const s=P.filter(p=>p.lote===lo),sd=s.map(p=>p.seed);
    l+=`<tr><td>${lo}</td><td>${[...new Set(s.map(p=>p.deck))].join(', ')}</td><td>${[...new Set(s.map(p=>p.adv))].join(', ')}</td><td>${s.length}</td><td>${Math.min(...sd)}–${Math.max(...sd)}</td></tr>`});
  document.getElementById('lotes').innerHTML=l+'</table>';
}
sel.onchange=render;document.getElementById('esp').onchange=render;render();
</script></body></html>"""

if __name__ == "__main__":
    main()
