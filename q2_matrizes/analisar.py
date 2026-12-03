#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Questão 2 - Análise dos resultados da multiplicação de matrizes.

Lê todos os arquivos resultados_*.csv gerados pelo comando bench de Questao2.java (um por computador),
calcula Aceleração (Speedup) e Eficiência, gera tabelas, gráficos e a seção do relatório (.docx).

Uso:
    python3 analisar.py resultados/ [--saida saida_q2/] [--maquinas resultados/maquinas.csv]

O hardware de cada computador (processador, núcleos, RAM, SO) é detectado pelo bench e vem nas últimas
colunas de cada resultados_*.csv. Um maquinas.csv opcional, com as mesmas colunas, completa ou corrige:
    maquina,cpu_modelo,nucleos_fisicos,threads_hw,ram_gb,so
    notebook-joao,Intel Core i5-1135G7,4,8,16,Windows 11
"""
import argparse
import glob
import os
import sys

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import pandas as pd
from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Inches, Pt, RGBColor

ESTRATEGIAS = ["LINHAS_IJK", "LINHAS_IKJ", "DINAMICA_IKJ", "BLOCOS"]
NOME_EST = {
    "LINHAS_IJK": "Linhas contíguas (ijk)",
    "LINHAS_IKJ": "Linhas contíguas (ikj)",
    "DINAMICA_IKJ": "Linhas dinâmicas (ikj)",
    "BLOCOS": "Blocos 2D (tiling)",
}


# ------------------------------------------------------------------ utilidades
def fmt(x, casas=2):
    """Formata número no padrão brasileiro (vírgula decimal)."""
    if pd.isna(x):
        return "-"
    s = f"{x:,.{casas}f}"
    return s.replace(",", "X").replace(".", ",").replace("X", ".")


def carregar(pasta):
    arqs = sorted(glob.glob(os.path.join(pasta, "resultados_*.csv")))
    if not arqs:
        sys.exit(f"Nenhum arquivo resultados_*.csv encontrado em {pasta}")
    df = pd.concat([pd.read_csv(a) for a in arqs], ignore_index=True)
    return df, arqs


def agregar(df):
    """Mediana dos tempos por configuração + Speedup e Eficiência."""
    chave = ["maquina", "cpus", "n", "algoritmo", "estrategia", "threads"]
    g = df.groupby(chave, as_index=False).agg(
        tempo_ms=("tempo_ms", "median"),
        desvio_ms=("tempo_ms", "std"),
        reps=("tempo_ms", "count"),
    )
    seq = g[g.algoritmo == "sequencial"]
    ts_ijk = seq[seq.estrategia == "ijk"].set_index(["maquina", "n"])["tempo_ms"].rename("ts_ijk")
    ts_ikj = seq[seq.estrategia == "ikj"].set_index(["maquina", "n"])["tempo_ms"].rename("ts_ikj")
    par = g[g.algoritmo == "paralelo"].copy()
    par = par.join(ts_ijk, on=["maquina", "n"]).join(ts_ikj, on=["maquina", "n"])
    par["speedup_ijk"] = par.ts_ijk / par.tempo_ms          # definição do enunciado: Sp = Ts / Tp (Ts = ijk tradicional)
    par["speedup_ikj"] = par.ts_ikj / par.tempo_ms          # comparação justa: sequencial já otimizado para cache
    # Escalabilidade: tempo da MESMA estratégia com 1 thread (menor nº de threads medido) / tempo com p threads.
    base = par.sort_values("threads").groupby(["maquina", "n", "estrategia"]).first()[["tempo_ms", "threads"]]
    base.columns = ["t_base", "thr_base"]
    par = par.join(base, on=["maquina", "n", "estrategia"])
    par["speedup_self"] = par.t_base / par.tempo_ms
    par["eficiencia"] = par.speedup_self / (par.threads / par.thr_base)   # E = Sp_escalab / p
    return g, seq, par


def ordenar_maquinas(par):
    return list(par.drop_duplicates("maquina").sort_values(["cpus", "maquina"]).maquina)


# -------------------------------------------------------------------- gráficos
def grafico_tempo_vs_n(seq, par, maq, caminho):
    s = seq[seq.maquina == maq]
    p = par[par.maquina == maq]
    ns = sorted(s.n.unique())
    ijk = [s[(s.n == n) & (s.estrategia == "ijk")].tempo_ms.iloc[0] for n in ns]
    ikj = [s[(s.n == n) & (s.estrategia == "ikj")].tempo_ms.iloc[0] for n in ns]
    best = [p[p.n == n].tempo_ms.min() for n in ns]
    plt.figure(figsize=(6.4, 4.2))
    plt.plot(ns, ijk, "o-", label="Sequencial ijk (tradicional)")
    plt.plot(ns, ikj, "s-", label="Sequencial ikj (cache-friendly)")
    plt.plot(ns, best, "^-", label="Paralelo (melhor configuração)")
    plt.yscale("log")
    plt.xlabel("Tamanho da matriz (n × n)")
    plt.ylabel("Tempo de execução (ms, escala log)")
    plt.title(f"Tempo × tamanho da matriz — {maq}")
    plt.grid(True, which="both", alpha=0.3)
    plt.legend()
    plt.tight_layout()
    plt.savefig(caminho, dpi=160)
    plt.close()


def grafico_speedup_vs_threads(par, maq, n, cpus, caminho):
    p = par[(par.maquina == maq) & (par.n == n)]
    fig, axs = plt.subplots(1, 2, figsize=(10.5, 4.2), sharex=True)
    for ax, col, tit in zip(
        axs,
        ["speedup_ijk", "speedup_ikj"],
        ["Sp = Ts(ijk) / Tp  (definição do enunciado)", "Sp = Ts(ikj) / Tp  (referência sequencial otimizada)"],
    ):
        for est in ESTRATEGIAS:
            d = p[p.estrategia == est].sort_values("threads")
            if len(d):
                ax.plot(d.threads, d[col], "o-", label=NOME_EST[est])
        ts = sorted(p.threads.unique())
        ax.plot(ts, ts, "k--", alpha=0.5, label="Ideal (Sp = p)")
        ax.axvline(cpus, color="red", ls=":", alpha=0.6, label=f"{cpus} CPU(s) lógicas")
        ax.set_xscale("log", base=2)
        ax.set_xticks(ts)
        ax.set_xticklabels([str(t) for t in ts])
        ax.set_xlabel("Número de threads")
        ax.set_ylabel("Speedup")
        ax.set_title(tit, fontsize=10)
        ax.grid(True, alpha=0.3)
    axs[0].legend(fontsize=8)
    fig.suptitle(f"Speedup × threads — {maq} (n = {n})")
    fig.tight_layout()
    fig.savefig(caminho, dpi=160)
    plt.close(fig)


def grafico_comparativo_maquinas(par, maquinas, estrategia, n, caminho):
    plt.figure(figsize=(6.4, 4.2))
    todas_t = set()
    for m in maquinas:
        d = par[(par.maquina == m) & (par.n == n) & (par.estrategia == estrategia)].sort_values("threads")
        cpus = int(d.cpus.iloc[0])
        plt.plot(d.threads, d.speedup_ikj, "o-", label=f"{m} ({cpus} CPUs)")
        todas_t |= set(d.threads)
    ts = sorted(todas_t)
    plt.plot(ts, ts, "k--", alpha=0.5, label="Ideal (Sp = p)")
    plt.xscale("log", base=2)
    plt.xticks(ts, [str(t) for t in ts])
    plt.xlabel("Número de threads")
    plt.ylabel("Speedup (vs sequencial ikj)")
    plt.title(f"Comparação entre máquinas — {NOME_EST[estrategia]}, n = {n}")
    plt.grid(True, alpha=0.3)
    plt.legend(fontsize=8)
    plt.tight_layout()
    plt.savefig(caminho, dpi=160)
    plt.close()


# ------------------------------------------------------------------ python-docx
def sombrear(celula, cor="D9E2F3"):
    tcPr = celula._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), cor)
    tcPr.append(shd)


def tabela(doc, cabecalho, linhas, larguras=None, tamanho=9):
    t = doc.add_table(rows=1, cols=len(cabecalho))
    t.style = "Table Grid"
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, h in enumerate(cabecalho):
        c = t.rows[0].cells[i]
        c.text = ""
        r = c.paragraphs[0].add_run(h)
        r.bold = True
        r.font.size = Pt(tamanho)
        c.paragraphs[0].alignment = WD_ALIGN_PARAGRAPH.CENTER
        sombrear(c)
    for linha in linhas:
        cels = t.add_row().cells
        for i, v in enumerate(linha):
            cels[i].text = ""
            r = cels[i].paragraphs[0].add_run(str(v))
            r.font.size = Pt(tamanho)
            cels[i].paragraphs[0].alignment = WD_ALIGN_PARAGRAPH.CENTER if i else WD_ALIGN_PARAGRAPH.LEFT
    if larguras:
        for row in t.rows:
            for i, w in enumerate(larguras):
                row.cells[i].width = Inches(w)
    doc.add_paragraph()
    return t


def legenda(doc, texto):
    p = doc.add_paragraph()
    r = p.add_run(texto)
    r.italic = True
    r.font.size = Pt(9)
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER


def aviso(doc, texto):
    p = doc.add_paragraph()
    r = p.add_run("ATENÇÃO: " + texto)
    r.bold = True
    r.font.color.rgb = RGBColor(0xC0, 0x00, 0x00)


def paragrafo(doc, texto, negrito_inicio=None):
    p = doc.add_paragraph()
    if negrito_inicio:
        p.add_run(negrito_inicio).bold = True
    p.add_run(texto)
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    return p


def marcador(doc, texto, negrito_inicio=None):
    p = doc.add_paragraph(style="List Bullet")
    if negrito_inicio:
        p.add_run(negrito_inicio).bold = True
    p.add_run(texto)
    return p


# ------------------------------------------------------------------------ main
def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("pasta")
    ap.add_argument("--saida", default="saida_q2")
    ap.add_argument("--maquinas", default=None, help="CSV opcional com a descrição do hardware")
    args = ap.parse_args()

    os.makedirs(args.saida, exist_ok=True)
    df, arqs = carregar(args.pasta)
    g, seq, par = agregar(df)
    maquinas = ordenar_maquinas(par)
    cpus_de = {m: int(par[par.maquina == m].cpus.iloc[0]) for m in maquinas}
    n_max = int(par.n.max())
    ns = sorted(par.n.unique())

    # Hardware: vem das colunas que o bench grava em cada resultados_*.csv (detectado automaticamente).
    # Um maquinas.csv opcional (mesmas colunas) completa ou corrige o que não foi detectado.
    colunas_hw = ["cpu_modelo", "nucleos_fisicos", "threads_hw", "ram_gb", "so"]
    info = None
    if all(c in df.columns for c in colunas_hw):
        info = (df.dropna(subset=["cpu_modelo"]).drop_duplicates("maquina")
                  .set_index("maquina")[colunas_hw])
        info = info if len(info) else None
    caminho_info = args.maquinas or os.path.join(args.pasta, "maquinas.csv")
    if os.path.exists(caminho_info):
        manual = pd.read_csv(caminho_info).set_index("maquina")
        info = manual if info is None else manual.combine_first(info)

    # --- tabelas completas em CSV (para anexo / conferência)
    par.sort_values(["maquina", "n", "estrategia", "threads"]).to_csv(
        os.path.join(args.saida, "tabela_completa_paralelo.csv"), index=False, float_format="%.4f")
    seq.sort_values(["maquina", "n", "estrategia"]).to_csv(
        os.path.join(args.saida, "tabela_completa_sequencial.csv"), index=False, float_format="%.4f")

    # --- gráficos
    figs = {}
    for m in maquinas:
        f1 = os.path.join(args.saida, f"tempo_vs_n_{m}.png")
        f2 = os.path.join(args.saida, f"speedup_vs_threads_{m}.png")
        grafico_tempo_vs_n(seq, par, m, f1)
        grafico_speedup_vs_threads(par, m, n_max, cpus_de[m], f2)
        figs[m] = (f1, f2)

    # melhor estratégia "global": a que mais vezes é a mais rápida (em n_max) entre as máquinas
    melhores_n_max = {}
    for m in maquinas:
        d = par[(par.maquina == m) & (par.n == n_max)]
        melhores_n_max[m] = d.loc[d.tempo_ms.idxmin()]
    contagem = pd.Series([r.estrategia for r in melhores_n_max.values()]).value_counts()
    est_global = contagem.index[0]
    f3 = os.path.join(args.saida, "comparativo_maquinas.png")
    if len(maquinas) >= 1:
        grafico_comparativo_maquinas(par, maquinas, est_global, n_max, f3)

    # ================================================================= DOCX
    doc = Document()
    st = doc.styles["Normal"]
    st.font.name = "Arial"
    st.font.size = Pt(11)
    for s in doc.sections:
        s.left_margin = s.right_margin = Inches(1)
        s.top_margin = s.bottom_margin = Inches(1)

    doc.add_heading("Questão 2 — Multiplicação de matrizes com threads (Java)", level=1)

    # ---- avisos de consistência
    if len(maquinas) < 3:
        aviso(doc, f"foram encontrados dados de apenas {len(maquinas)} computador(es); o enunciado exige no mínimo "
                   "3 computadores com quantidades diferentes de CPUs.")
    elif len(set(cpus_de.values())) < 3:
        aviso(doc, "há menos de 3 quantidades distintas de CPUs entre os computadores medidos; o enunciado pede "
                   "computadores com diferentes quantidades de CPUs.")

    # ---- 1. programas
    doc.add_heading("1. Descrição dos programas", level=2)
    paragrafo(doc, "Foram implementadas, em Java, duas versões do produto de matrizes quadradas C = A × B "
                   "(n × n, elementos double), reunidas no arquivo Questao2.java: uma sequencial "
                   "(comando seq) e uma paralela (comando par), esta última usando explicitamente a classe "
                   "java.lang.Thread, com número de threads escolhido pelo usuário.")
    paragrafo(doc, "Versões sequenciais. ", None)
    marcador(doc, " algoritmo tradicional de três laços (i, j, k). É a referência Ts do enunciado. Acessa B por "
                  "coluna, o que é desfavorável à cache.", "ijk:")
    marcador(doc, " mesma complexidade O(n³), com os laços reordenados (i, k, j), de modo que A, B e C são "
                  "percorridas por linha. Foi incluída para separar o ganho causado pelo melhor uso da cache do "
                  "ganho causado pelo paralelismo.", "ikj:")
    paragrafo(doc, "Versão paralela. Como o enunciado deixa a divisão de tarefas a cargo da equipe, foram "
                   "implementadas e comparadas quatro estratégias:")
    marcador(doc, " cada thread recebe uma faixa contígua de n/T linhas de C e usa o laço ijk.", "Linhas contíguas (ijk):")
    marcador(doc, " mesma divisão de linhas, com o laço ikj.", "Linhas contíguas (ikj):")
    marcador(doc, " as linhas são distribuídas em pequenos pedaços (chunks de n/(16·T) linhas) retirados de um contador "
                  "atômico compartilhado (AtomicInteger); threads mais rápidas pegam mais trabalho, o que equilibra a carga.",
             "Linhas dinâmicas (ikj):")
    marcador(doc, " C é dividida em blocos de 64 × 64 elementos, também distribuídos dinamicamente, e o produto é "
                  "calculado por blocos (loop tiling) para manter os dados na cache.", "Blocos 2D:")
    paragrafo(doc, "Sincronização. Cada elemento C[i][j] é escrito por exatamente uma thread (as tarefas são partições "
                   "disjuntas de C) e A e B são apenas lidas; portanto não há condição de corrida e não é necessário "
                   "mutex durante o cálculo. A única sincronização é o join() de todas as threads ao final. Nas "
                   "estratégias dinâmicas, a distribuição de trabalho usa apenas um contador atômico. A corretude foi "
                   "verificada em todas as execuções comparando o resultado de cada versão paralela com o da versão "
                   "sequencial (tolerância relativa de 1e-9, necessária porque a ordem das somas altera o arredondamento).")

    # ---- 2. metodologia
    doc.add_heading("2. Metodologia dos experimentos", level=2)
    marcador(doc, f" n ∈ {{{', '.join(str(int(n)) for n in ns)}}}; threads ∈ "
                  f"{{{', '.join(str(int(t)) for t in sorted(par.threads.unique()))}}}.", "Parâmetros:")
    reps = int(g.reps.max())
    marcador(doc, f" cada configuração foi executada {reps} vezes e o valor reportado é a mediana (robusta a "
                  "picos causados pelo sistema operacional).", "Repetições:")
    marcador(doc, " antes de cada medição a JVM é aquecida por pelo menos 1,5 s, para que o compilador JIT já tenha "
                  "otimizado o código; sem isso a comparação sequencial × paralelo seria distorcida.", "Aquecimento:")
    marcador(doc, " System.nanoTime(), somente o cálculo do produto (a geração das matrizes não entra no tempo).", "Tempo:")
    marcador(doc, " Sp = Ts / Tp, em que Ts é o tempo da versão sequencial e Tp o da paralela com p threads. "
                  "Reportamos duas métricas de aceleração: Sp(ijk), com Ts do algoritmo tradicional (definição do enunciado), e "
                  "Sp(ikj), com Ts do sequencial otimizado para cache. A eficiência E = [T(1 thread) / T(p threads)] / p "
                  "é calculada sobre a própria estratégia paralela, o que mede somente a escalabilidade com o número de "
                  "threads (E próximo de 100% indica escalabilidade ideal). Como a estratégia de blocos já é mais rápida que o "
                  "ikj simples mesmo com 1 thread, Sp(ikj) pode superar p sem que isso seja escalabilidade superlinear.", "Aceleração (Speedup):")

    doc.add_paragraph()
    doc.add_paragraph("Computadores utilizados:").runs[0].bold = True
    cab = ["Computador", "CPUs lógicas (JVM)"]
    usa_info = info is not None
    if usa_info:
        cab += ["Processador", "Núcleos", "Threads HW", "RAM (GB)", "SO"]
    linhas = []
    for m in maquinas:
        l = [m, cpus_de[m]]
        if usa_info:
            if m in info.index:
                r = info.loc[m]
                l += [r.get("cpu_modelo", "-"), r.get("nucleos_fisicos", "-"), r.get("threads_hw", "-"),
                      r.get("ram_gb", "-"), r.get("so", "-")]
            else:
                l += ["-"] * 5
        linhas.append(l)
    tabela(doc, cab, linhas)
    if not usa_info:
        aviso(doc, "os CSVs não trazem o hardware (foram gerados por uma versão antiga do bench). Rode o bench "
                   "de novo ou crie resultados/maquinas.csv (maquina,cpu_modelo,nucleos_fisicos,threads_hw,"
                   "ram_gb,so) e rode o script novamente para detalhar o hardware nesta tabela.")

    # ---- 3. resultados
    doc.add_heading("3. Resultados", level=2)
    doc.add_heading("3.1 Resumo: melhor configuração por tamanho de matriz", level=3)
    for m in maquinas:
        paragrafo(doc, f"{m} — {cpus_de[m]} CPU(s) lógica(s)", None).runs[0].bold = True
        linhas = []
        for n in ns:
            p = par[(par.maquina == m) & (par.n == n)]
            b = p.loc[p.tempo_ms.idxmin()]
            linhas.append([int(n), fmt(b.ts_ijk, 1), fmt(b.ts_ikj, 1), NOME_EST[b.estrategia], int(b.threads),
                           fmt(b.tempo_ms, 1), fmt(b.speedup_ijk), fmt(b.speedup_ikj), fmt(b.eficiencia * 100, 0) + "%"])
        tabela(doc, ["n", "Ts ijk (ms)", "Ts ikj (ms)", "Melhor estratégia", "Threads", "Tp (ms)",
                     "Sp (ijk)", "Sp (ikj)", "Efic."], linhas, tamanho=8)
        doc.add_picture(figs[m][0], width=Inches(5.0))
        doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
        legenda(doc, f"Figura — Tempo de execução em função do tamanho da matriz ({m}).")

    doc.add_heading(f"3.2 Speedup por estratégia e número de threads (n = {n_max})", level=3)
    for m in maquinas:
        paragrafo(doc, f"{m} — {cpus_de[m]} CPU(s) lógica(s)", None).runs[0].bold = True
        p = par[(par.maquina == m) & (par.n == n_max)]
        ts = sorted(p.threads.unique())
        linhas = []
        for est in ESTRATEGIAS:
            l = [NOME_EST[est]]
            for t in ts:
                d = p[(p.estrategia == est) & (p.threads == t)]
                l.append(f"{fmt(d.tempo_ms.iloc[0], 0)} ms\nSp={fmt(d.speedup_ijk.iloc[0])} / {fmt(d.speedup_ikj.iloc[0])}" if len(d) else "-")
            linhas.append(l)
        tabela(doc, ["Estratégia"] + [f"{int(t)} thr." for t in ts], linhas, tamanho=8)
        legenda(doc, f"Tempo (mediana) e Speedup — formato \"Sp(ijk) / Sp(ikj)\" — {m}, n = {n_max}.")
        doc.add_picture(figs[m][1], width=Inches(6.4))
        doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
        legenda(doc, f"Figura — Speedup em função do número de threads ({m}). A linha vermelha marca o número de CPUs lógicas.")

    doc.add_heading("3.3 Comparação entre os computadores", level=3)
    linhas = []
    for m in maquinas:
        b = melhores_n_max[m]
        linhas.append([m, cpus_de[m], fmt(b.ts_ijk, 0), fmt(b.ts_ikj, 0), NOME_EST[b.estrategia], int(b.threads),
                       fmt(b.tempo_ms, 0), fmt(b.speedup_ijk), fmt(b.speedup_ikj), fmt(b.eficiencia * 100, 0) + "%"])
    tabela(doc, ["Computador", "CPUs", "Ts ijk (ms)", "Ts ikj (ms)", "Melhor estratégia", "Thr.", "Tp (ms)",
                 "Sp (ijk)", "Sp (ikj)", "Efic."], linhas, tamanho=8)
    legenda(doc, f"Melhor configuração de cada computador para n = {n_max}.")
    doc.add_picture(f3, width=Inches(5.0))
    doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
    legenda(doc, f"Figura — Speedup (vs ikj) de cada computador com a estratégia {NOME_EST[est_global]}.")

    # ---- 4. análise (texto derivado dos dados)
    doc.add_heading("4. Análise", level=2)
    doc.add_heading("4.1 Impacto das diferentes CPUs", level=3)
    ordem = sorted(maquinas, key=lambda m: cpus_de[m])
    sp = {m: melhores_n_max[m].speedup_ikj for m in ordem}
    for m in ordem:
        b = melhores_n_max[m]
        marcador(doc, f" {cpus_de[m]} CPU(s) lógica(s); melhor resultado com {int(b.threads)} thread(s) "
                      f"({NOME_EST[b.estrategia]}): {fmt(b.tempo_ms, 0)} ms, Sp(ikj) = {fmt(b.speedup_ikj)} "
                      f"e Sp(ijk) = {fmt(b.speedup_ijk)}.", f"{m}:")
    if len(ordem) >= 2:
        valores = [sp[m] for m in ordem]
        monotono = all(valores[i] <= valores[i + 1] + 0.05 for i in range(len(valores) - 1))
        if monotono and valores[-1] > valores[0] * 1.15:
            paragrafo(doc, f"O speedup real do paralelismo (Sp(ikj)) cresceu com o número de CPUs, de "
                           f"{fmt(valores[0])} em {ordem[0]} ({cpus_de[ordem[0]]} CPU) para {fmt(valores[-1])} em "
                           f"{ordem[-1]} ({cpus_de[ordem[-1]]} CPUs), como esperado.")
        else:
            paragrafo(doc, "O speedup real do paralelismo (Sp(ikj)) não cresceu de forma proporcional ao número de "
                           "CPUs lógicas entre os computadores. Isso é esperado quando há limitações como largura de "
                           "banda de memória compartilhada, CPUs lógicas que são hyper-threads (e não núcleos físicos), "
                           "ou diferenças de frequência e de cache entre os processadores.")
    # decomposição do ganho
    ganho_cache = [melhores_n_max[m].ts_ijk / melhores_n_max[m].ts_ikj for m in ordem]
    paragrafo(doc, f"Decomposição do ganho: o Sp(ijk) total é o produto de dois fatores, Sp(ijk) = [Ts(ijk)/Ts(ikj)] × "
                   f"[Ts(ikj)/Tp]. O primeiro fator, que é puramente de cache e independe de threads, variou de "
                   f"{fmt(min(ganho_cache))}× a {fmt(max(ganho_cache))}× entre os computadores (n = {n_max}). Por isso o "
                   "Sp(ijk) pode superar o número de threads sem que o paralelismo seja superlinear: parte do ganho "
                   "vem da reorganização dos laços (e, no caso dos blocos, do tiling).")

    # eficiência com mais threads que CPUs
    sobre = par[(par.n == n_max) & (par.threads > par.cpus) & (par.estrategia == est_global)]
    if len(sobre):
        piores = []
        for m in ordem:
            d = par[(par.maquina == m) & (par.n == n_max) & (par.estrategia == est_global)].sort_values("threads")
            ate_cpus = d[d.threads <= cpus_de[m]]
            alem = d[d.threads > cpus_de[m]]
            if len(ate_cpus) and len(alem):
                piores.append(f"em {m}, o melhor Sp(ikj) com até {cpus_de[m]} thread(s) foi "
                              f"{fmt(ate_cpus.speedup_ikj.max())} e com mais threads que CPUs foi "
                              f"{fmt(alem.speedup_ikj.max())}")
        if piores:
            paragrafo(doc, "Threads além do número de CPUs (estratégia " + NOME_EST[est_global] + "): "
                           + "; ".join(piores) + ". Se o ganho com mais threads que CPUs não supera o obtido até o "
                           "número de CPUs, isso é consistente com a disputa pelo processador e a troca de contexto; "
                           "se supera, a equipe deve discutir a causa (por exemplo, CPUs lógicas que são hyper-threads "
                           "ocultando latência de memória).")

    doc.add_heading("4.2 Comparação das estratégias de divisão de trabalho", level=3)
    for m in ordem:
        d = par[(par.maquina == m) & (par.n == n_max)]
        melhor_por_est = d.loc[d.groupby("estrategia").tempo_ms.idxmin()].sort_values("tempo_ms")
        ranking = "; ".join(f"{NOME_EST[r.estrategia]} ({fmt(r.tempo_ms, 0)} ms com {int(r.threads)} thr.)"
                            for r in melhor_por_est.itertuples())
        marcador(doc, f" {ranking}.", f"{m} (da mais rápida para a mais lenta):")
    paragrafo(doc, f"A estratégia que foi a mais rápida em mais computadores foi \"{NOME_EST[est_global]}\" "
                   f"({int(contagem.iloc[0])} de {len(maquinas)}).")
    ikj_vence = all(
        par[(par.maquina == m) & (par.n == n_max) & (par.estrategia != "LINHAS_IJK")].tempo_ms.min()
        < par[(par.maquina == m) & (par.n == n_max) & (par.estrategia == "LINHAS_IJK")].tempo_ms.min()
        for m in maquinas)
    if ikj_vence:
        paragrafo(doc, "Em todos os computadores, alguma estratégia baseada em ikj ou em blocos superou a estratégia "
                       "ijk com a mesma divisão de linhas. Isso é consistente com o melhor uso da cache: no ikj cada "
                       "thread percorre B e C linha a linha (acessos sequenciais em memória), e o tiling reduz ainda "
                       "mais as faltas de cache nas matrizes grandes.")
    else:
        paragrafo(doc, "Em pelo menos um computador a estratégia ijk com divisão por linhas não foi superada pelas "
                       "demais para n = %d; a equipe deve discutir o motivo (por exemplo, limitação por largura de "
                       "banda de memória ou ruído de medição)." % n_max)

    doc.add_heading("4.3 Efeito do tamanho da matriz", level=3)
    ganhos = []
    for m in ordem:
        sp_por_n = [par[(par.maquina == m) & (par.n == n)].speedup_ikj.max() for n in ns]
        ganhos.append(f"{m}: Sp(ikj) de {fmt(sp_por_n[0])} (n = {int(ns[0])}) a {fmt(sp_por_n[-1])} (n = {int(ns[-1])})")
    paragrafo(doc, "Variação do melhor Sp(ikj) com o tamanho da matriz — " + "; ".join(ganhos) + ".")
    cresce = all(par[(par.maquina == m) & (par.n == ns[-1])].speedup_ikj.max()
                 >= par[(par.maquina == m) & (par.n == ns[0])].speedup_ikj.max() for m in ordem)
    if cresce:
        paragrafo(doc, "O speedup foi maior nas matrizes maiores em todos os computadores. Para matrizes pequenas, o "
                       "custo de criar e finalizar as threads (e do join) é comparável ao tempo de cálculo; conforme n "
                       "cresce (trabalho O(n³) contra overhead aproximadamente fixo), o overhead se dilui.")
    else:
        paragrafo(doc, "O speedup não cresceu monotonicamente com n em todos os computadores; a equipe deve discutir "
                       "possíveis causas (cache, memória, variação de medição).")

    # ---- 5. conclusão
    doc.add_heading("5. Configuração de melhor desempenho e conclusões", level=2)
    for m in ordem:
        b = melhores_n_max[m]
        marcador(doc, f" estratégia {NOME_EST[b.estrategia]} com {int(b.threads)} thread(s) para n = {n_max}: "
                      f"{fmt(b.tempo_ms, 0)} ms (sequencial ijk: {fmt(b.ts_ijk, 0)} ms; Sp(ijk) = "
                      f"{fmt(b.speedup_ijk)}; Sp(ikj) = {fmt(b.speedup_ikj)}).", f"{m}:")
    import math
    razoes = [melhores_n_max[m].threads / cpus_de[m] for m in ordem]
    if all(abs(math.log2(r)) <= 1 for r in razoes):
        paragrafo(doc, "Em todos os computadores, o número de threads da melhor configuração ficou entre 0,5× e 2× o "
                       "número de CPUs lógicas, isto é, próximo do paralelismo disponível no hardware.")
    else:
        paragrafo(doc, "Em pelo menos um computador a melhor configuração usou um número de threads bem diferente do "
                       "número de CPUs lógicas; vale discutir o motivo.")
    paragrafo(doc, f"A estratégia vencedora na maioria dos computadores foi \"{NOME_EST[est_global]}\".")

    # ---- 6. apêndice
    doc.add_page_break()
    doc.add_heading("Apêndice — Resultados completos por tamanho de matriz", level=2)
    paragrafo(doc, "Tempo (mediana, em ms) e Speedup Sp(ijk) / Sp(ikj) de todas as configurações. Os dados brutos "
                   "estão nos arquivos resultados_*.csv e as tabelas completas em tabela_completa_*.csv.")
    for m in ordem:
        for n in ns:
            p = par[(par.maquina == m) & (par.n == n)]
            ts = sorted(p.threads.unique())
            linhas = []
            for est in ESTRATEGIAS:
                l = [NOME_EST[est]]
                for t in ts:
                    d = p[(p.estrategia == est) & (p.threads == t)]
                    l.append(f"{fmt(d.tempo_ms.iloc[0], 1)}\n{fmt(d.speedup_ijk.iloc[0])} / {fmt(d.speedup_ikj.iloc[0])}" if len(d) else "-")
                linhas.append(l)
            s = seq[(seq.maquina == m) & (seq.n == n)]
            tsi = s[s.estrategia == "ijk"].tempo_ms.iloc[0]
            tsk = s[s.estrategia == "ikj"].tempo_ms.iloc[0]
            paragrafo(doc, f"{m}, n = {int(n)} — Ts(ijk) = {fmt(tsi, 1)} ms; Ts(ikj) = {fmt(tsk, 1)} ms",
                      None).runs[0].bold = True
            tabela(doc, ["Estratégia"] + [f"{int(t)} thr." for t in ts], linhas, tamanho=8)

    # ---- fontes
    doc.add_heading("Fontes e referências", level=2)
    marcador(doc, "Código-fonte Java e script de análise desenvolvidos com auxílio de IA (Claude, Anthropic) e "
                  "revisados/executados pela equipe. [A equipe deve ajustar esta linha conforme o uso real.]")
    marcador(doc, "Documentação oficial da classe java.lang.Thread e do pacote java.util.concurrent.atomic (Oracle).")
    marcador(doc, "Material da disciplina de Sistemas Operacionais (UFAM) — enunciado do Trabalho Prático 2.")

    caminho_docx = os.path.join(args.saida, "relatorio_Q2_matrizes.docx")
    doc.save(caminho_docx)

    print(f"Máquinas: {', '.join(f'{m} ({cpus_de[m]} CPUs)' for m in maquinas)}")
    print(f"Estratégia mais rápida (n={n_max}): {est_global}")
    print(f"Arquivos gerados em: {args.saida}")


if __name__ == "__main__":
    main()
