import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/*
 * =====================================================================================================
 *  Trabalho Prático 2 (Sistemas Operacionais, UFAM) - Questão 2
 *  Multiplicação de matrizes n x n (C = A x B) sequencial e paralela com java.lang.Thread.
 *  Parte da Pessoa 2.
 * =====================================================================================================
 *
 *  ARQUIVOS
 *  --------
 *    Questao2.java          a questão inteira em um único arquivo (este):
 *                             Matriz     utilitários (gerar matriz, checksum, comparação, warm-up)
 *                             Sequencial programa 1: versão sequencial (ijk e ikj)
 *                             Paralela   programa 2: versão paralela com java.lang.Thread (4 estratégias)
 *                             Benchmark  executa todos os experimentos e grava os CSVs de cada computador
 *                             Tabelas    calcula mediana, Speedup e Eficiência e grava o CSV de tabelas
 *                             Hardware   detecta processador, núcleos, RAM e SO do computador
 *    analisar.py            junta os CSVs, gera gráficos e o .docx
 *    resultados/
 *      resultados_<nome>.csv, tabelas_<nome>.csv   gerados pelo bench, um par por computador
 *
 *  1. EXECUTAR
 *  -----------
 *  Requer JDK 17 ou superior (testado com Java 21 e 26). Não precisa compilar antes: o java compila
 *  o arquivo em memória e não gera nenhum .class.
 *
 *      java Questao2.java <comando> ...
 *
 *  O primeiro argumento é o comando: seq, par, bench ou tabelas. Sem argumentos, mostra o uso.
 *
 *  2. EXECUTAR OS PROGRAMAS INDIVIDUALMENTE (demonstração)
 *  -------------------------------------------------------
 *      java Questao2.java seq <n> [ijk|ikj]
 *      java Questao2.java par <n> <threads> [LINHAS_IJK|LINHAS_IKJ|DINAMICA_IKJ|BLOCOS]
 *
 *      java Questao2.java seq 1000 ijk
 *      java Questao2.java par 1000 8 BLOCOS
 *
 *  seq: ijk é o algoritmo tradicional (Ts do Speedup); ikj reordena os laços para usar melhor a cache.
 *  par: estratégia padrão DINAMICA_IKJ.
 *  Cada execução imprime tempo e checksum. Para a mesma matriz (sementes fixas), O CHECKSUM DEVE SER
 *  IGUAL em todas as versões; é assim que se confere a corretude rapidamente.
 *
 *  3. RODAR OS EXPERIMENTOS (em CADA um dos 3 computadores)
 *  --------------------------------------------------------
 *  Use computadores com quantidades de CPUs diferentes (o enunciado exige no mínimo 3).
 *  Dê um nome a cada um:
 *
 *      java Questao2.java bench --maquina notebook-joao --threads 1,2,4,8,16,32
 *                               --saida resultados/resultados_notebook-joao.csv
 *
 *  Opções (todas opcionais, valor padrão ao lado):
 *    --tamanhos 200,400,800,1200,1600   tamanhos n das matrizes n x n (se o computador aguentar, inclua 2000)
 *    --threads  1,2,4,8,16              quantidades de threads. Inclua valores ACIMA do nº de CPUs para
 *                                       mostrar o efeito. A EQUIPE USA 1,2,4,8,16,32 NAS TRÊS MÁQUINAS.
 *    --reps     5                       repetições por configuração (a análise usa a MEDIANA)
 *    --saida    resultados_<nome>.csv   onde gravar as medições
 *    --tabelas  arquivo.csv             onde gravar o CSV de tabelas
 *                                       (padrão: tabelas_<nome>.csv na mesma pasta do --saida)
 *
 *  Ao terminar, o bench grava DOIS arquivos:
 *    - resultados_<nome>.csv: medições brutas (uma linha por repetição), lidas pelo analisar.py;
 *    - tabelas_<nome>.csv: tabelas calculadas a partir dessas medições, prontas para o Excel/LibreOffice:
 *        1. resumo de todas as configurações (mediana, mínimo, máximo, desvio, Sp(ijk), Sp(ikj), eficiência);
 *        2. tempo mediano por estratégia x nº de threads (com os tempos sequenciais ao lado);
 *        3. Speedup Sp(ijk) = Ts(ijk)/Tp;  4. Speedup Sp(ikj) = Ts(ikj)/Tp;  5. Eficiência (%);
 *        6. melhor configuração paralela para cada n.
 *
 *  Para gerar as tabelas de um CSV de medições já existente, sem rodar o benchmark de novo:
 *
 *      java Questao2.java tabelas resultados/resultados_notebook-joao.csv [tabelas_notebook-joao.csv]
 *
 *  Dicas para medições confiáveis:
 *    - Notebook na tomada, modo de desempenho, FECHE NAVEGADOR E OUTROS PROGRAMAS durante a execução.
 *    - Não use o computador enquanto o benchmark roda. Leva de ~10 a ~25 minutos com os valores padrão.
 *    - Use os MESMOS PARÂMETROS nos três computadores (senão os gráficos comparativos perdem sentido).
 *    - O programa imprime "ERRO:" (em stderr) caso alguma versão paralela produza resultado diferente
 *      do sequencial. Não deve aparecer nenhum.
 *    - Para um teste rápido antes da rodada final: --tamanhos 200,400 --threads 1,2,4 --reps 2
 *
 *  Hardware: NÃO PRECISA PREENCHER NADA. O bench detecta sozinho, em Windows, Linux e macOS, o modelo do
 *  processador, os núcleos físicos, as CPUs lógicas, a RAM e o SO, mostra no início da execução e grava
 *  nas últimas colunas de cada linha do resultados_<nome>.csv:
 *      ...,tempo_ms,cpu_modelo,nucleos_fisicos,threads_hw,ram_gb,so
 *  Assim cada computador leva a própria descrição junto com as medições, e basta copiar os
 *  resultados_*.csv das três máquinas para a mesma pasta. Se algum campo sair vazio (sem permissão para
 *  consultar o SO, por exemplo), crie resultados/maquinas.csv com essas mesmas colunas (começando por
 *  maquina, com o nome IDÊNTICO ao de --maquina); o analisar.py usa esse arquivo para completar.
 *
 *  4. GERAR TABELAS, GRÁFICOS E A SEÇÃO DO RELATÓRIO
 *  -------------------------------------------------
 *  Junte os resultados_*.csv dos três computadores na pasta resultados/ e rode (precisa de Python 3 com
 *  pandas, matplotlib e python-docx:  pip install pandas matplotlib python-docx):
 *
 *      python3 analisar.py resultados/ --saida saida_q2/
 *
 *  Saída em saida_q2/:
 *    - relatorio_Q2_matrizes.docx: seção pronta para entrar no relatório da equipe (descrição dos
 *      programas, metodologia, tabelas, gráficos, análise e conclusão, apêndice com todas as tabelas);
 *    - tempo_vs_n_<maquina>.png, speedup_vs_threads_<maquina>.png, comparativo_maquinas.png;
 *    - tabela_completa_paralelo.csv e tabela_completa_sequencial.csv.
 *  O script avisa em vermelho no próprio documento se houver menos de 3 computadores ou menos de
 *  3 quantidades distintas de CPUs.
 *
 *  REVISE O TEXTO DA ANÁLISE (seção 4 do .docx). Ele é gerado a partir dos números e usa frases
 *  condicionais, mas a equipe deve ler, conferir se as conclusões fazem sentido para os seus dados e
 *  acrescentar a sua interpretação (por exemplo, por que um computador escalou pior).
 *  Atualize também a seção "Fontes".
 *
 *  5. DECISÕES DE PROJETO (resumo para a defesa)
 *  ---------------------------------------------
 *    - Divisão de trabalho sem sincronização: cada thread escreve numa região disjunta de C; A e B só
 *      são lidas. Não há condição de corrida, só join() no fim.
 *    - Quatro estratégias comparadas, para cumprir o "realizem diversos testes buscando a melhor
 *      configuração": linhas contíguas (ijk), linhas contíguas (ikj), linhas dinâmicas (ikj) e
 *      blocos 2D (tiling 64x64).
 *    - Dois Ts de referência. O enunciado define Sp = Ts/Tp. Usamos o ijk tradicional como Ts (Sp(ijk)),
 *      mas também reportamos Sp(ikj), porque parte do ganho das versões otimizadas vem da cache e não do
 *      paralelismo. A eficiência é medida contra a própria estratégia com 1 thread.
 *    - Warm-up do JIT de pelo menos 1,5 s antes de cada medição e mediana de várias repetições; sem isso
 *      os resultados em Java ficam distorcidos (a primeira execução inclui tempo de compilação JIT).
 * =====================================================================================================
 */
public class Questao2 {

    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            uso();
            return;
        }
        String[] resto = new String[args.length - 1];
        System.arraycopy(args, 1, resto, 0, resto.length);

        switch (args[0].toLowerCase()) {
            case "seq":   Sequencial.main(resto); break;
            case "par":   Paralela.main(resto);   break;
            case "bench": Benchmark.main(resto);  break;
            case "tabelas":
                if (resto.length < 1) { uso(); break; }
                Tabelas.deArquivo(resto[0], resto.length > 1 ? resto[1] : null);
                break;
            default:      uso();
        }
    }

    static void uso() {
        System.out.println("Uso:");
        System.out.println("  java Questao2.java seq   <n> [ijk|ikj]");
        System.out.println("  java Questao2.java par   <n> <threads> [LINHAS_IJK|LINHAS_IKJ|DINAMICA_IKJ|BLOCOS]");
        System.out.println("  java Questao2.java bench --maquina NOME [--tamanhos 200,400,800,1200,1600] "
                + "[--threads 1,2,4,8,16] [--reps 5] [--saida arquivo.csv] [--tabelas tabelas.csv]");
        System.out.println("  java Questao2.java tabelas <resultados_NOME.csv> [tabelas_NOME.csv]");
    }

    // =====================================================================================
    // Utilitários
    // =====================================================================================

    /** Utilitários para matrizes quadradas n x n de double. */
    static final class Matriz {

        private Matriz() {}

        /** Gera uma matriz n x n com valores pseudoaleatórios em [0, 1). A semente fixa garante reprodutibilidade. */
        static double[][] aleatoria(int n, long semente) {
            Random r = new Random(semente);
            double[][] m = new double[n][n];
            for (int i = 0; i < n; i++)
                for (int j = 0; j < n; j++)
                    m[i][j] = r.nextDouble();
            return m;
        }

        /**
         * Aquecimento (warm-up) da JVM: executa a tarefa repetidamente até acumular pelo menos
         * 1,5 s e 5 execuções, para que o compilador JIT já tenha otimizado o código antes da medição.
         * Sem isso, a primeira execução medida inclui tempo de interpretação/compilação e distorce
         * a comparação entre versões (um erro comum em benchmarks Java).
         */
        static void aquecer(Runnable tarefa) {
            long inicio = System.nanoTime();
            int exec = 0;
            while (exec < 5 || (System.nanoTime() - inicio) < 1_500_000_000L) {
                tarefa.run();
                exec++;
                if (exec >= 2000) break;
            }
        }

        /** Soma de todos os elementos (checksum para conferir se duas versões produzem o mesmo resultado). */
        static double soma(double[][] m) {
            double s = 0;
            for (double[] linha : m)
                for (double v : linha)
                    s += v;
            return s;
        }

        /**
         * Compara duas matrizes com tolerância relativa. A tolerância é necessária porque
         * a ordem das somas (ijk x ikj x blocos) muda o arredondamento do ponto flutuante.
         */
        static boolean iguais(double[][] a, double[][] b, double tolRel) {
            if (a.length != b.length) return false;
            for (int i = 0; i < a.length; i++) {
                for (int j = 0; j < a[i].length; j++) {
                    double x = a[i][j], y = b[i][j];
                    double dif = Math.abs(x - y);
                    if (dif > tolRel * Math.max(1.0, Math.max(Math.abs(x), Math.abs(y)))) return false;
                }
            }
            return true;
        }
    }

    // =====================================================================================
    // Programa 1: versão SEQUENCIAL
    // =====================================================================================

    /**
     * Algoritmos:
     *   ijk : algoritmo tradicional de três laços (baseline "Ts" usado no cálculo do Speedup).
     *   ikj : mesma complexidade O(n^3), mas com os laços reordenados para percorrer B e C por
     *         linha (melhor uso da cache). Serve para mostrar que parte do ganho vem da cache e
     *         não do paralelismo, e para uma comparação mais justa.
     */
    static final class Sequencial {

        private Sequencial() {}

        /** Algoritmo tradicional: C[i][j] = soma_k A[i][k] * B[k][j]. Acessa B por coluna (ruim para a cache). */
        static double[][] ijk(double[][] a, double[][] b, int n) {
            double[][] c = new double[n][n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    double soma = 0;
                    for (int k = 0; k < n; k++) {
                        soma += a[i][k] * b[k][j];
                    }
                    c[i][j] = soma;
                }
            }
            return c;
        }

        /** Laços reordenados (i, k, j): acessos sequenciais em B[k][*] e C[i][*]. */
        static double[][] ikj(double[][] a, double[][] b, int n) {
            double[][] c = new double[n][n];
            for (int i = 0; i < n; i++) {
                double[] ci = c[i];
                for (int k = 0; k < n; k++) {
                    double aik = a[i][k];
                    double[] bk = b[k];
                    for (int j = 0; j < n; j++) {
                        ci[j] += aik * bk[j];
                    }
                }
            }
            return c;
        }

        static void main(String[] args) {
            if (args.length < 1) {
                System.out.println("Uso: java Questao2.java seq <n> [ijk|ikj]");
                return;
            }
            int n = Integer.parseInt(args[0]);
            String algoritmo = args.length > 1 ? args[1].toLowerCase() : "ijk";

            double[][] a = Matriz.aleatoria(n, 1L);
            double[][] b = Matriz.aleatoria(n, 2L);

            // Aquecimento da JVM (JIT) com uma matriz pequena, para não distorcer a medição.
            int nw = Math.min(n, 300);
            double[][] aw = Matriz.aleatoria(nw, 1L), bw = Matriz.aleatoria(nw, 2L);
            Matriz.aquecer(() -> { if (algoritmo.equals("ikj")) ikj(aw, bw, nw); else ijk(aw, bw, nw); });

            long ini = System.nanoTime();
            double[][] c = algoritmo.equals("ikj") ? ikj(a, b, n) : ijk(a, b, n);
            long fim = System.nanoTime();

            System.out.printf("Sequencial (%s) | n = %d | tempo = %.3f ms | checksum = %.6e%n",
                    algoritmo, n, (fim - ini) / 1e6, Matriz.soma(c));
        }
    }

    // =====================================================================================
    // Programa 2: versão PARALELA com java.lang.Thread
    // =====================================================================================

    /**
     * Por que não há condição de corrida: cada elemento C[i][j] é escrito por exatamente UMA thread
     * (as tarefas são partições disjuntas de C), e A e B são apenas lidas. Logo não é preciso
     * sincronização (mutex/synchronized) durante o cálculo; basta o join() no final.
     *
     * Estratégias de divisão de trabalho (o enunciado deixa isso a cargo da equipe):
     *
     *   LINHAS_IJK   : cada thread recebe uma faixa contígua de linhas de C (n/T linhas) e usa o laço
     *                  tradicional ijk. É a paralelização "ingênua" da versão sequencial de referência.
     *   LINHAS_IKJ   : mesma divisão, mas com laços reordenados (i,k,j) para aproveitar a cache.
     *   DINAMICA_IKJ : as linhas são distribuídas em pequenos pedaços (chunks) retirados de um contador
     *                  atômico compartilhado. Threads mais rápidas pegam mais trabalho (balanceamento de
     *                  carga), útil quando há mais threads que núcleos ou núcleos com velocidades diferentes.
     *   BLOCOS       : C é dividida em tiles TAM_BLOCO x TAM_BLOCO, também distribuídos dinamicamente, e
     *                  o produto é feito por blocos (tiling) para manter os dados na cache L1/L2.
     */
    static final class Paralela {

        private Paralela() {}

        enum Estrategia { LINHAS_IJK, LINHAS_IKJ, DINAMICA_IKJ, BLOCOS }

        /** Tamanho do tile da estratégia BLOCOS (64x64 doubles = 32 KB por bloco). Ajustável. */
        static int TAM_BLOCO = 64;

        static double[][] multiplicar(double[][] a, double[][] b, int n, int numThreads, Estrategia est) {
            double[][] c = new double[n][n];
            int t = Math.max(1, Math.min(numThreads, n)); // não faz sentido ter mais threads que linhas
            Thread[] threads = new Thread[t];

            // Estado compartilhado usado apenas para distribuição dinâmica de trabalho.
            final AtomicInteger proximaLinha = new AtomicInteger(0);
            final AtomicInteger proximoBloco = new AtomicInteger(0);
            final int chunk = Math.max(1, n / (t * 16));
            final int blocosPorLado = (n + TAM_BLOCO - 1) / TAM_BLOCO;
            final int totalBlocos = blocosPorLado * blocosPorLado;

            for (int id = 0; id < t; id++) {
                final int ini = (int) ((long) n * id / t);
                final int fim = (int) ((long) n * (id + 1) / t);

                Runnable tarefa;
                switch (est) {
                    case LINHAS_IJK:
                        tarefa = () -> linhasIJK(a, b, c, n, ini, fim);
                        break;
                    case LINHAS_IKJ:
                        tarefa = () -> linhasIKJ(a, b, c, n, ini, fim);
                        break;
                    case DINAMICA_IKJ:
                        tarefa = () -> {
                            int inicio;
                            while ((inicio = proximaLinha.getAndAdd(chunk)) < n) {
                                linhasIKJ(a, b, c, n, inicio, Math.min(n, inicio + chunk));
                            }
                        };
                        break;
                    case BLOCOS:
                    default:
                        tarefa = () -> {
                            int bloco;
                            while ((bloco = proximoBloco.getAndIncrement()) < totalBlocos) {
                                int ii = (bloco / blocosPorLado) * TAM_BLOCO;
                                int jj = (bloco % blocosPorLado) * TAM_BLOCO;
                                bloco(a, b, c, n, ii, jj);
                            }
                        };
                        break;
                }
                threads[id] = new Thread(tarefa, "worker-" + id);
                threads[id].start();
            }

            for (Thread th : threads) {
                try {
                    th.join(); // barreira: só continua quando todas terminarem
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
            }
            return c;
        }

        // ------------------------------------------------------------ kernels

        private static void linhasIJK(double[][] a, double[][] b, double[][] c, int n, int ini, int fim) {
            for (int i = ini; i < fim; i++) {
                for (int j = 0; j < n; j++) {
                    double soma = 0;
                    for (int k = 0; k < n; k++) {
                        soma += a[i][k] * b[k][j];
                    }
                    c[i][j] = soma;
                }
            }
        }

        private static void linhasIKJ(double[][] a, double[][] b, double[][] c, int n, int ini, int fim) {
            for (int i = ini; i < fim; i++) {
                double[] ci = c[i];
                for (int k = 0; k < n; k++) {
                    double aik = a[i][k];
                    double[] bk = b[k];
                    for (int j = 0; j < n; j++) {
                        ci[j] += aik * bk[j];
                    }
                }
            }
        }

        /** Calcula o tile de C que começa em (ii, jj), percorrendo A e B também em tiles ao longo de k. */
        private static void bloco(double[][] a, double[][] b, double[][] c, int n, int ii, int jj) {
            int iMax = Math.min(ii + TAM_BLOCO, n);
            int jMax = Math.min(jj + TAM_BLOCO, n);
            for (int kk = 0; kk < n; kk += TAM_BLOCO) {
                int kMax = Math.min(kk + TAM_BLOCO, n);
                for (int i = ii; i < iMax; i++) {
                    double[] ci = c[i];
                    for (int k = kk; k < kMax; k++) {
                        double aik = a[i][k];
                        double[] bk = b[k];
                        for (int j = jj; j < jMax; j++) {
                            ci[j] += aik * bk[j];
                        }
                    }
                }
            }
        }

        static void main(String[] args) {
            if (args.length < 2) {
                System.out.println("Uso: java Questao2.java par <n> <threads> [LINHAS_IJK|LINHAS_IKJ|DINAMICA_IKJ|BLOCOS]");
                return;
            }
            int n = Integer.parseInt(args[0]);
            int numThreads = Integer.parseInt(args[1]);
            Estrategia est = args.length > 2 ? Estrategia.valueOf(args[2].toUpperCase()) : Estrategia.DINAMICA_IKJ;

            double[][] a = Matriz.aleatoria(n, 1L);
            double[][] b = Matriz.aleatoria(n, 2L);

            // Aquecimento da JVM (JIT).
            int nw = Math.min(n, 300);
            double[][] aw = Matriz.aleatoria(nw, 1L), bw = Matriz.aleatoria(nw, 2L);
            Matriz.aquecer(() -> multiplicar(aw, bw, nw, numThreads, est));

            long ini = System.nanoTime();
            double[][] c = multiplicar(a, b, n, numThreads, est);
            long fim = System.nanoTime();

            System.out.printf("Paralelo (%s) | n = %d | threads = %d | tempo = %.3f ms | checksum = %.6e%n",
                    est, n, numThreads, (fim - ini) / 1e6, Matriz.soma(c));
        }
    }

    // =====================================================================================
    // Benchmark: executa todos os experimentos e grava o CSV
    // =====================================================================================

    /**
     * Metodologia:
     *  - Aquecimento (warm-up) da JVM (>= 1,5 s) antes de medir cada configuração, para o JIT não distorcer.
     *  - Cada configuração é medida --reps vezes; o analisar.py usa a MEDIANA (robusta a picos).
     *  - O resultado de cada estratégia paralela é conferido contra a versão sequencial (corretude).
     *  - Tempo medido com System.nanoTime(), somente o cálculo (sem gerar as matrizes).
     */
    static final class Benchmark {

        private Benchmark() {}

        static final double TOLERANCIA = 1e-9;

        /** Colunas de hardware repetidas em cada linha do CSV de medições (detectadas no início). */
        static String hwCsv = "";

        static void main(String[] args) throws IOException {
            String maquina = "maquina";
            int[] tamanhos = {200, 400, 800, 1200, 1600};
            int[] threads = {1, 2, 4, 8, 16};
            int reps = 5;
            String saida = null;
            String saidaTabelas = null;

            for (int i = 0; i < args.length - 1; i += 2) {
                switch (args[i]) {
                    case "--maquina":  maquina = args[i + 1]; break;
                    case "--tamanhos": tamanhos = lista(args[i + 1]); break;
                    case "--threads":  threads = lista(args[i + 1]); break;
                    case "--reps":     reps = Integer.parseInt(args[i + 1]); break;
                    case "--saida":    saida = args[i + 1]; break;
                    case "--tabelas":  saidaTabelas = args[i + 1]; break;
                    default: System.err.println("Argumento desconhecido: " + args[i]);
                }
            }
            if (saida == null) saida = "resultados_" + maquina + ".csv";
            if (saidaTabelas == null) saidaTabelas = Tabelas.nomePadrao(saida);

            List<Medicao> medicoes = new ArrayList<>();

            int cpus = Runtime.getRuntime().availableProcessors();
            Hardware hw = Hardware.detectar();
            hwCsv = hw.csv();
            System.out.printf("Maquina: %s | CPUs logicas visiveis a JVM: %d | Java %s%n",
                    maquina, cpus, System.getProperty("java.version"));
            System.out.println("Hardware: " + hw.descricao());
            System.out.println("Saida: " + saida);

            try (PrintWriter csv = new PrintWriter(new FileWriter(saida))) {
                csv.println("maquina,cpus,n,algoritmo,estrategia,threads,rep,tempo_ms," + Hardware.CABECALHO);

                for (int n : tamanhos) {
                    System.out.printf("%n=== n = %d ===%n", n);
                    double[][] a = Matriz.aleatoria(n, 1L);
                    double[][] b = Matriz.aleatoria(n, 2L);

                    // Referência para conferir corretude (ikj sequencial; rápida mesmo para n grande).
                    double[][] ref = Sequencial.ikj(a, b, n);

                    // ---------- sequencial ----------
                    medicoes.add(medirSequencial("ijk", a, b, n, reps, ref, maquina, cpus, csv));
                    medicoes.add(medirSequencial("ikj", a, b, n, reps, ref, maquina, cpus, csv));

                    // ---------- paralelo ----------
                    for (Paralela.Estrategia est : Paralela.Estrategia.values()) {
                        for (int t : threads) {
                            medicoes.add(medirParalelo(est, t, a, b, n, reps, ref, maquina, cpus, csv));
                        }
                    }
                    csv.flush();
                }
            }
            System.out.println("\nConcluido. Resultados em " + saida);

            // ---------- tabelas (mediana, Speedup, Eficiência) ----------
            Tabelas.escrever(saidaTabelas, maquina, cpus, hw.descricao(), medicoes);
            System.out.println("Tabelas em " + saidaTabelas);
        }

        static Medicao medirSequencial(String alg, double[][] a, double[][] b, int n, int reps,
                                    double[][] ref, String maquina, int cpus, PrintWriter csv) {
            // aquecimento
            final int nw = Math.min(n, 300);
            final double[][] aw = Matriz.aleatoria(nw, 1L), bw = Matriz.aleatoria(nw, 2L);
            Matriz.aquecer(() -> {
                if (alg.equals("ikj")) Sequencial.ikj(aw, bw, nw);
                else Sequencial.ijk(aw, bw, nw);
            });
            List<Double> tempos = new ArrayList<>();
            for (int r = 1; r <= reps; r++) {
                long ini = System.nanoTime();
                double[][] c = alg.equals("ikj") ? Sequencial.ikj(a, b, n) : Sequencial.ijk(a, b, n);
                double ms = (System.nanoTime() - ini) / 1e6;
                if (r == 1 && !Matriz.iguais(c, ref, TOLERANCIA))
                    System.err.println("ERRO: resultado sequencial " + alg + " difere da referência!");
                tempos.add(ms);
                csv.printf(Locale.US, "%s,%d,%d,sequencial,%s,1,%d,%.4f,%s%n", maquina, cpus, n, alg, r, ms, hwCsv);
            }
            System.out.printf("  seq %-3s            | mediana = %10.2f ms%n", alg, mediana(tempos));
            return new Medicao(n, "sequencial", alg, 1, tempos);
        }

        static Medicao medirParalelo(Paralela.Estrategia est, int t, double[][] a, double[][] b,
                                  int n, int reps, double[][] ref, String maquina, int cpus, PrintWriter csv) {
            final int nw = Math.min(n, 300);
            final double[][] aw = Matriz.aleatoria(nw, 1L), bw = Matriz.aleatoria(nw, 2L);
            Matriz.aquecer(() -> Paralela.multiplicar(aw, bw, nw, t, est));

            List<Double> tempos = new ArrayList<>();
            for (int r = 1; r <= reps; r++) {
                long ini = System.nanoTime();
                double[][] c = Paralela.multiplicar(a, b, n, t, est);
                double ms = (System.nanoTime() - ini) / 1e6;
                if (r == 1 && !Matriz.iguais(c, ref, TOLERANCIA))
                    System.err.println("ERRO: resultado de " + est + " com " + t + " threads difere da referência!");
                tempos.add(ms);
                csv.printf(Locale.US, "%s,%d,%d,paralelo,%s,%d,%d,%.4f,%s%n", maquina, cpus, n, est, t, r, ms, hwCsv);
            }
            System.out.printf("  par %-12s T=%-2d | mediana = %10.2f ms%n", est, t, mediana(tempos));
            return new Medicao(n, "paralelo", est.name(), t, tempos);
        }

        static double mediana(List<Double> v) {
            List<Double> s = new ArrayList<>(v);
            Collections.sort(s);
            int m = s.size();
            return m % 2 == 1 ? s.get(m / 2) : (s.get(m / 2 - 1) + s.get(m / 2)) / 2.0;
        }

        static int[] lista(String csv) {
            String[] p = csv.split(",");
            int[] r = new int[p.length];
            for (int i = 0; i < p.length; i++) r[i] = Integer.parseInt(p[i].trim());
            return r;
        }
    }

    // =====================================================================================
    // Hardware: detecta processador, núcleos, RAM e SO da máquina onde o bench roda
    // =====================================================================================

    /**
     * Especificações da máquina, descobertas sozinhas em Windows, Linux e macOS. Vão para as últimas
     * colunas de cada linha do resultados_NOME.csv, então cada computador leva a sua descrição junto
     * com as medições e não é preciso preencher nenhum arquivo à mão. Campo não detectado = vazio.
     */
    static final class Hardware {
        static final String CABECALHO = "cpu_modelo,nucleos_fisicos,threads_hw,ram_gb,so";

        final String cpuModelo;
        final String nucleos;   // texto: pode ficar vazio se não for possível detectar
        final String threads;
        final String ramGb;
        final String so;

        private Hardware(String cpuModelo, String nucleos, String threads, String ramGb, String so) {
            this.cpuModelo = limpar(cpuModelo);
            this.nucleos = limpar(nucleos);
            this.threads = limpar(threads);
            this.ramGb = limpar(ramGb);
            this.so = limpar(so);
        }

        static Hardware deColunas(String cpu, String nucleos, String threads, String ram, String so) {
            return new Hardware(cpu, nucleos, threads, ram, so);
        }

        String csv() { return String.join(",", cpuModelo, nucleos, threads, ramGb, so); }

        String descricao() {
            StringBuilder s = new StringBuilder(cpuModelo.isEmpty() ? "processador não detectado" : cpuModelo);
            if (!nucleos.isEmpty()) s.append(" | ").append(nucleos).append(" núcleos físicos");
            s.append(" | ").append(threads).append(" CPUs lógicas");
            if (!ramGb.isEmpty()) s.append(" | ").append(ramGb).append(" GB de RAM");
            if (!so.isEmpty()) s.append(" | ").append(so);
            return s.toString();
        }

        static Hardware detectar() {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            String modelo = "";
            int nucleos = 0;
            try {
                if (os.contains("win")) {
                    // uma linha "modelo|núcleos" por processador físico (soquete)
                    String saida = rodar("powershell", "-NoProfile", "-Command",
                            "Get-CimInstance Win32_Processor | ForEach-Object { $_.Name + '|' + $_.NumberOfCores }");
                    for (String l : saida.split("\\R")) {
                        String[] p = l.split("\\|");
                        if (p.length != 2) continue;
                        if (modelo.isEmpty()) modelo = p[0];
                        nucleos += inteiro(p[1]);
                    }
                } else if (os.contains("mac")) {
                    modelo = rodar("sysctl", "-n", "machdep.cpu.brand_string");
                    nucleos = inteiro(rodar("sysctl", "-n", "hw.physicalcpu"));
                } else {
                    // Linux: núcleos físicos = pares distintos (physical id, core id) em /proc/cpuinfo
                    java.util.Set<String> pares = new java.util.HashSet<>();
                    String fisico = "0";
                    for (String l : java.nio.file.Files.readAllLines(java.nio.file.Paths.get("/proc/cpuinfo"))) {
                        int c = l.indexOf(':');
                        if (c < 0) continue;
                        String k = l.substring(0, c).trim(), v = l.substring(c + 1).trim();
                        if (k.equals("model name") && modelo.isEmpty()) modelo = v;
                        else if (k.equals("physical id")) fisico = v;
                        else if (k.equals("core id")) pares.add(fisico + ":" + v);
                    }
                    nucleos = pares.size();
                    if (modelo.isEmpty() || nucleos == 0) {        // ARM e outros: usa o lscpu
                        int porSoquete = 0, soquetes = 1;
                        for (String l : rodar("lscpu").split("\\R")) {
                            int c = l.indexOf(':');
                            if (c < 0) continue;
                            String k = l.substring(0, c).trim(), v = l.substring(c + 1).trim();
                            if (k.equals("Model name") && modelo.isEmpty()) modelo = v;
                            else if (k.equals("Core(s) per socket")) porSoquete = inteiro(v);
                            else if (k.equals("Socket(s)")) soquetes = Math.max(1, inteiro(v));
                        }
                        if (nucleos == 0) nucleos = porSoquete * soquetes;
                    }
                }
            } catch (Exception e) {
                // sem permissão ou comando ausente: os campos ficam vazios
            }

            String ram = "";
            try {
                long bytes = ((com.sun.management.OperatingSystemMXBean)
                        java.lang.management.ManagementFactory.getOperatingSystemMXBean()).getTotalMemorySize();
                ram = String.valueOf(Math.round(bytes / (1024.0 * 1024 * 1024)));
            } catch (Throwable e) {
                // JVM sem com.sun.management: RAM fica vazia
            }

            return new Hardware(modelo, nucleos > 0 ? String.valueOf(nucleos) : "",
                    String.valueOf(Runtime.getRuntime().availableProcessors()), ram, sistema(os));
        }

        private static String sistema(String os) {
            if (os.contains("win")) return System.getProperty("os.name");
            if (os.contains("mac")) return "macOS " + System.getProperty("os.version");
            try {
                for (String l : java.nio.file.Files.readAllLines(java.nio.file.Paths.get("/etc/os-release")))
                    if (l.startsWith("PRETTY_NAME=")) return l.substring(12).replace("\"", "");
            } catch (Exception e) {
                // sem /etc/os-release
            }
            return System.getProperty("os.name") + " " + System.getProperty("os.version");
        }

        /** Executa um comando do SO e devolve a saída (vazia se falhar ou passar de 15 s). */
        private static String rodar(String... comando) {
            try {
                Process p = new ProcessBuilder(comando).redirectErrorStream(true).start();
                p.getOutputStream().close();
                String saida = new String(p.getInputStream().readAllBytes()).trim();
                if (!p.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); return ""; }
                return p.exitValue() == 0 ? saida : "";
            } catch (Exception e) {
                return "";
            }
        }

        private static int inteiro(String s) {
            try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
        }

        /** Tira (R)/(TM), vírgulas (separador do CSV) e espaços repetidos. */
        private static String limpar(String s) {
            if (s == null) return "";
            return s.replace("(R)", "").replace("(TM)", "").replace("(tm)", "")
                    .replace(',', ' ').replace('"', ' ').replaceAll("\\s+", " ").trim();
        }
    }

    // =====================================================================================
    // Tabelas: resumo das medições (mediana, Speedup, Eficiência) em um CSV
    // =====================================================================================

    /** Todas as repetições de uma configuração (n, algoritmo, estratégia, threads). */
    static final class Medicao {
        final int n;
        final String algoritmo;   // "sequencial" ou "paralelo"
        final String estrategia;  // ijk/ikj (sequencial) ou nome da Estrategia (paralelo)
        final int threads;
        final List<Double> tempos;

        Medicao(int n, String algoritmo, String estrategia, int threads, List<Double> tempos) {
            this.n = n;
            this.algoritmo = algoritmo;
            this.estrategia = estrategia;
            this.threads = threads;
            this.tempos = tempos;
        }

        boolean paralelo() { return algoritmo.equals("paralelo"); }
        double mediana()   { return Benchmark.mediana(tempos); }
        double minimo()    { return Collections.min(tempos); }
        double maximo()    { return Collections.max(tempos); }

        /** Desvio-padrão amostral (n - 1), o mesmo que o pandas usa no analisar.py. */
        double desvio() {
            int k = tempos.size();
            if (k < 2) return Double.NaN;
            double media = 0;
            for (double v : tempos) media += v;
            media /= k;
            double s = 0;
            for (double v : tempos) s += (v - media) * (v - media);
            return Math.sqrt(s / (k - 1));
        }
    }

    /**
     * Gera o CSV de tabelas. Definições (as mesmas do analisar.py):
     *   Sp(ijk)         = Ts(ijk sequencial) / Tp      definição do enunciado (Ts = algoritmo tradicional)
     *   Sp(ikj)         = Ts(ikj sequencial) / Tp      comparação justa, sequencial já otimizado para cache
     *   Sp(escalab.)    = T(mesma estratégia com o menor nº de threads medido) / Tp
     *   Eficiência (%)  = 100 * Sp(escalab.) / (p / p_base)
     * Todos os tempos são a MEDIANA das repetições.
     *
     * O arquivo tem várias tabelas, uma após a outra, separadas por uma linha em branco e com uma
     * linha de título. Separador vírgula e ponto decimal; abre no Excel/LibreOffice/Google Planilhas.
     */
    static final class Tabelas {

        private Tabelas() {}

        /** resultados/resultados_X.csv -> resultados/tabelas_X.csv (o analisar.py só lê resultados_*.csv). */
        static String nomePadrao(String arquivoMedicoes) {
            java.io.File f = new java.io.File(arquivoMedicoes);
            String nome = f.getName();
            nome = nome.startsWith("resultados_") ? "tabelas_" + nome.substring("resultados_".length())
                                                  : "tabelas_" + nome;
            if (!nome.toLowerCase().endsWith(".csv")) nome += ".csv";
            return f.getParent() == null ? nome : new java.io.File(f.getParent(), nome).getPath();
        }

        /** Lê um CSV de medições já gravado pelo bench e gera as tabelas. */
        static void deArquivo(String entrada, String saida) throws IOException {
            List<String> linhas = java.nio.file.Files.readAllLines(java.nio.file.Paths.get(entrada));
            java.util.Map<String, Medicao> porChave = new java.util.LinkedHashMap<>();
            String maquina = null, descricaoHw = null;
            int cpus = 0;
            for (int i = 1; i < linhas.size(); i++) {              // linha 0 = cabeçalho
                String l = linhas.get(i).trim();
                if (l.isEmpty()) continue;
                String[] p = l.split(",", -1);
                if (p.length < 8) continue;
                if (maquina == null) {
                    maquina = p[0];
                    cpus = Integer.parseInt(p[1].trim());
                    if (p.length >= 13) descricaoHw = Hardware.deColunas(p[8], p[9], p[10], p[11], p[12]).descricao();
                }
                final int n = Integer.parseInt(p[2].trim());
                final String alg = p[3].trim(), est = p[4].trim();
                final int t = Integer.parseInt(p[5].trim());
                double tempo = Double.parseDouble(p[7].trim());
                porChave.computeIfAbsent(chave(n, alg, est, t), k -> new Medicao(n, alg, est, t, new ArrayList<>()))
                        .tempos.add(tempo);
            }
            if (porChave.isEmpty()) {
                System.err.println("Nenhuma medição encontrada em " + entrada);
                return;
            }
            if (saida == null) saida = nomePadrao(entrada);
            escrever(saida, maquina, cpus, descricaoHw, new ArrayList<>(porChave.values()));
            System.out.println("Tabelas em " + saida);
        }

        static void escrever(String arquivo, String maquina, int cpus, String descricaoHw,
                             List<Medicao> medicoes) throws IOException {
            java.util.Map<String, Medicao> idx = new java.util.HashMap<>();
            java.util.TreeSet<Integer> ns = new java.util.TreeSet<>();
            java.util.TreeSet<Integer> ts = new java.util.TreeSet<>();
            List<String> ests = new ArrayList<>();
            for (Medicao m : medicoes) {
                idx.put(chave(m.n, m.algoritmo, m.estrategia, m.threads), m);
                ns.add(m.n);
                if (m.paralelo()) {
                    ts.add(m.threads);
                    if (!ests.contains(m.estrategia)) ests.add(m.estrategia);
                }
            }

            // ---- cálculos
            java.util.function.ToDoubleFunction<Medicao> spIjk = m -> tempoSeq(idx, m.n, "ijk") / m.mediana();
            java.util.function.ToDoubleFunction<Medicao> spIkj = m -> tempoSeq(idx, m.n, "ikj") / m.mediana();
            java.util.function.ToDoubleFunction<Medicao> spEscalab = m -> {
                Medicao base = base(idx, ts, m);
                return base == null ? Double.NaN : base.mediana() / m.mediana();
            };
            java.util.function.ToDoubleFunction<Medicao> eficiencia = m -> {
                Medicao base = base(idx, ts, m);
                return base == null ? Double.NaN
                        : 100.0 * (base.mediana() / m.mediana()) / ((double) m.threads / base.threads);
            };

            try (PrintWriter out = new PrintWriter(arquivo, "UTF-8")) {
                out.print('﻿'); // BOM: faz o Excel reconhecer os acentos (UTF-8)
                out.println("Questão 2 - Multiplicação de matrizes," + maquina + "," + cpus + " CPUs lógicas");
                if (descricaoHw != null) out.println("Hardware: " + descricaoHw.replace(',', ' '));
                out.println("Tempos = mediana das repetições (ms). Sp(ijk) = Ts(ijk)/Tp; Sp(ikj) = Ts(ikj)/Tp; "
                        + "Eficiência = Sp(escalabilidade)/p");
                out.println();

                // ---- Tabela 1: todas as configurações
                out.println("Tabela 1 - Resumo de todas as configurações");
                out.println("n,algoritmo,estrategia,threads,reps,mediana_ms,min_ms,max_ms,desvio_ms,"
                        + "speedup_ijk,speedup_ikj,speedup_escalabilidade,eficiencia_pct");
                for (int n : ns) {
                    for (String alg : new String[] {"ijk", "ikj"}) {
                        Medicao m = idx.get(chave(n, "sequencial", alg, 1));
                        if (m == null) continue;
                        out.println(String.join(",", "" + n, "sequencial", alg, "1", "" + m.tempos.size(),
                                f(m.mediana(), 3), f(m.minimo(), 3), f(m.maximo(), 3), f(m.desvio(), 3),
                                f(spIjk.applyAsDouble(m), 3), f(spIkj.applyAsDouble(m), 3), "", ""));
                    }
                    for (String est : ests) {
                        for (int t : ts) {
                            Medicao m = idx.get(chave(n, "paralelo", est, t));
                            if (m == null) continue;
                            out.println(String.join(",", "" + n, "paralelo", est, "" + t, "" + m.tempos.size(),
                                    f(m.mediana(), 3), f(m.minimo(), 3), f(m.maximo(), 3), f(m.desvio(), 3),
                                    f(spIjk.applyAsDouble(m), 3), f(spIkj.applyAsDouble(m), 3),
                                    f(spEscalab.applyAsDouble(m), 3), f(eficiencia.applyAsDouble(m), 1)));
                        }
                    }
                }
                out.println();

                // ---- Tabelas 2 a 5: estratégia x threads, para cada n
                pivo(out, "Tabela 2 - Tempo mediano (ms) por estratégia e nº de threads",
                        idx, ns, ts, ests, Medicao::mediana, 3, true);
                pivo(out, "Tabela 3 - Speedup Sp(ijk) = Ts(ijk sequencial) / Tp",
                        idx, ns, ts, ests, spIjk, 3, false);
                pivo(out, "Tabela 4 - Speedup Sp(ikj) = Ts(ikj sequencial) / Tp",
                        idx, ns, ts, ests, spIkj, 3, false);
                pivo(out, "Tabela 5 - Eficiência (%) = Sp(escalabilidade) / p",
                        idx, ns, ts, ests, eficiencia, 1, false);

                // ---- Tabela 6: melhor configuração paralela para cada n
                out.println("Tabela 6 - Melhor configuração paralela para cada n (menor tempo mediano)");
                out.println("n,estrategia,threads,mediana_ms,ts_ijk_ms,ts_ikj_ms,speedup_ijk,speedup_ikj,eficiencia_pct");
                for (int n : ns) {
                    Medicao melhor = null;
                    for (Medicao m : medicoes)
                        if (m.n == n && m.paralelo() && (melhor == null || m.mediana() < melhor.mediana()))
                            melhor = m;
                    if (melhor == null) continue;
                    out.println(String.join(",", "" + n, melhor.estrategia, "" + melhor.threads,
                            f(melhor.mediana(), 3), f(tempoSeq(idx, n, "ijk"), 3), f(tempoSeq(idx, n, "ikj"), 3),
                            f(spIjk.applyAsDouble(melhor), 3), f(spIkj.applyAsDouble(melhor), 3),
                            f(eficiencia.applyAsDouble(melhor), 1)));
                }
            }
        }

        /** Uma tabela com uma linha por (n, estratégia) e uma coluna por quantidade de threads. */
        private static void pivo(PrintWriter out, String titulo, java.util.Map<String, Medicao> idx,
                                 java.util.TreeSet<Integer> ns, java.util.TreeSet<Integer> ts, List<String> ests,
                                 java.util.function.ToDoubleFunction<Medicao> valor, int casas,
                                 boolean comSequencial) {
            out.println(titulo);
            StringBuilder cab = new StringBuilder("n,estrategia");
            if (comSequencial) cab.append(",seq_ijk,seq_ikj");
            for (int t : ts) cab.append(",T=").append(t);
            out.println(cab);
            for (int n : ns) {
                for (String est : ests) {
                    StringBuilder l = new StringBuilder().append(n).append(',').append(est);
                    if (comSequencial)
                        l.append(',').append(f(tempoSeq(idx, n, "ijk"), casas))
                         .append(',').append(f(tempoSeq(idx, n, "ikj"), casas));
                    for (int t : ts) {
                        Medicao m = idx.get(chave(n, "paralelo", est, t));
                        l.append(',').append(m == null ? "" : f(valor.applyAsDouble(m), casas));
                    }
                    out.println(l);
                }
            }
            out.println();
        }

        /** Mediana do sequencial (ijk ou ikj) para o tamanho n, ou NaN se não foi medido. */
        private static double tempoSeq(java.util.Map<String, Medicao> idx, int n, String alg) {
            Medicao m = idx.get(chave(n, "sequencial", alg, 1));
            return m == null ? Double.NaN : m.mediana();
        }

        /** Medição da mesma estratégia e mesmo n com o menor nº de threads (base da escalabilidade). */
        private static Medicao base(java.util.Map<String, Medicao> idx, java.util.TreeSet<Integer> ts, Medicao m) {
            for (int t : ts) {
                Medicao b = idx.get(chave(m.n, "paralelo", m.estrategia, t));
                if (b != null) return b;
            }
            return null;
        }

        private static String chave(int n, String alg, String est, int t) {
            return n + "|" + alg + "|" + est + "|" + t;
        }

        private static String f(double v, int casas) {
            return Double.isNaN(v) || Double.isInfinite(v) ? "" : String.format(Locale.US, "%." + casas + "f", v);
        }
    }
}
