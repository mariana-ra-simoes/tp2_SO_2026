"""
Benchmark da Questão 1 (produto escalar).
Roda de dentro da pasta questao1:  python bench_q1.py
Gera: resultados_q1.csv, tabelas_q1.md, grafico_tempo_q1.png, grafico_speedup_q1.png
Requer: JDK (javac/java) e, para os gráficos, matplotlib (pip install matplotlib).
"""
import csv, os, platform, subprocess, sys

TAMANHOS = [1_000, 10_000, 100_000, 1_000_000, 10_000_000,100_000_000]
THREADS = [1, 2, 4, 8, 16]
REPS = 10  # o tempo reportado é a MÉDIA das repetições
SEQ_DIR, PAR_DIR, OUT = "sem threads", "com threads", "out"

def compilar():
    os.makedirs(OUT, exist_ok=True)
    subprocess.run(["javac", "-d", OUT,
                    os.path.join(SEQ_DIR, "ProdutoEscalarSequencial.java"),
                    os.path.join(PAR_DIR, "ProdutoEscalarParalelo.java")], check=True)

def rodar(classe, *args):
    saida = subprocess.run(["java", "-Xmx4g", "-cp", OUT, classe, *map(str, args)],
                           capture_output=True, text=True, check=True).stdout.strip()
    return saida.split(",")  # versao,n,threads,tempo_ms,resultado

def main():
    compilar()
    maquina = platform.node()
    cpus = os.cpu_count()
    print(f"Máquina: {maquina} | CPUs lógicas: {cpus}")

    linhas = []
    for n in TAMANHOS:
        _, _, _, ts, _ = rodar("ProdutoEscalarSequencial", n, REPS)
        ts = float(ts)
        print(f"n={n:>11,} sequencial: {ts:.3f} ms")
        for p in THREADS:
            _, _, _, tp, _ = rodar("ProdutoEscalarParalelo", n, p, REPS)
            tp = float(tp)
            sp = ts / tp if tp > 0 else 0
            eficiencia = sp / p
            print(f"   p={p:>2}: {tp:.3f} ms  speedup={sp:.2f}  efic.={eficiencia:.2f}")
            linhas.append([maquina, cpus, n, p, f"{ts:.4f}", f"{tp:.4f}", f"{sp:.4f}", f"{eficiencia:.4f}"])

    with open("resultados_q1.csv", "w", newline="") as f:
        w = csv.writer(f)
        w.writerow(["maquina", "cpus", "n", "threads", "Ts_ms", "Tp_ms", "speedup", "eficiencia"])
        w.writerows(linhas)
    print("Salvo em resultados_q1.csv")

    # Tabelas em Markdown (tempo e speedup), prontas para colar no relatório
    with open("tabelas_q1.md", "w", encoding="utf-8") as f:
        f.write(f"# Máquina: {maquina} ({cpus} CPUs lógicas)\n\n")
        f.write("## Tempo (ms) - média de %d execuções\n\n" % REPS)
        f.write("| n | Sequencial | " + " | ".join(f"p={p}" for p in THREADS) + " |\n")
        f.write("|---|---|" + "---|" * len(THREADS) + "\n")
        for n in TAMANHOS:
            ls = [l for l in linhas if int(l[2]) == n]
            f.write(f"| {n:,} | {float(ls[0][4]):.3f} | " + " | ".join(f"{float(l[5]):.3f}" for l in ls) + " |\n")
        f.write("\n## Speedup (Sp = Ts/Tp)\n\n")
        f.write("| n | " + " | ".join(f"p={p}" for p in THREADS) + " |\n")
        f.write("|---|" + "---|" * len(THREADS) + "\n")
        for n in TAMANHOS:
            ls = [l for l in linhas if int(l[2]) == n]
            f.write(f"| {n:,} | " + " | ".join(f"{float(l[6]):.2f}" for l in ls) + " |\n")
    print("Tabelas salvas em tabelas_q1.md")

    try:
        import matplotlib.pyplot as plt
    except ImportError:
        print("matplotlib não instalado: pule os gráficos ou rode  pip install matplotlib")
        return

    # Gráfico 1: tempo x tamanho (sequencial vs. paralelo com o melhor p de cada n)
    seq = {int(l[2]): float(l[4]) for l in linhas}
    melhor = {}
    for l in linhas:
        n, tp = int(l[2]), float(l[5])
        if n not in melhor or tp < melhor[n][0]:
            melhor[n] = (tp, int(l[3]))
    ns = sorted(seq)
    plt.figure()
    plt.plot(ns, [seq[n] for n in ns], "o-", label="Sequencial")
    plt.plot(ns, [melhor[n][0] for n in ns], "s-", label="Paralelo (melhor nº de threads)")
    plt.xscale("log"); plt.yscale("log")
    plt.xlabel("Tamanho do vetor"); plt.ylabel("Tempo (ms)")
    plt.title(f"Produto escalar - {cpus} CPUs lógicas"); plt.legend(); plt.grid(True, which="both", alpha=.3)
    plt.savefig("grafico_tempo_q1.png", dpi=150)

    # Gráfico 2: speedup x threads para cada tamanho
    plt.figure()
    for n in ns:
        pts = [(int(l[3]), float(l[6])) for l in linhas if int(l[2]) == n]
        plt.plot([p for p, _ in pts], [s for _, s in pts], "o-", label=f"n={n:,}")
    plt.plot(THREADS, THREADS, "k--", alpha=.4, label="ideal")
    plt.xlabel("Threads"); plt.ylabel("Speedup")
    plt.title("Speedup do produto escalar"); plt.legend(); plt.grid(True, alpha=.3)
    plt.savefig("grafico_speedup_q1.png", dpi=150)
    print("Gráficos salvos.")

if __name__ == "__main__":
    main()
