import java.util.Random;

/**
 * Questão 1 - Produto escalar PARALELO com número variável de threads.
 * Uso: java ProdutoEscalarParalelo <tamanho> <threads> [repeticoes]  (tempo = média das repetições)
 * Saída (CSV): versao,n,threads,tempo_ms,resultado
 *
 * Estratégia: o vetor é dividido em blocos contíguos, um por thread.
 * Cada thread calcula uma soma parcial em sua própria posição de um vetor
 * (sem compartilhar variável => sem necessidade de sincronização).
 * A thread principal faz join() e soma os parciais.
 */
public class ProdutoEscalarParalelo {

    static class Trabalhador extends Thread {
        private final double[] a, b;
        private final int inicio, fim;
        private final double[] parciais;
        private final int id;

        Trabalhador(double[] a, double[] b, int inicio, int fim, double[] parciais, int id) {
            this.a = a; this.b = b;
            this.inicio = inicio; this.fim = fim;
            this.parciais = parciais; this.id = id;
        }

        @Override
        public void run() {
            double soma = 0;
            for (int i = inicio; i < fim; i++) {
                soma += a[i] * b[i];
            }
            parciais[id] = soma;
        }
    }

    static double produtoEscalar(double[] a, double[] b, int numThreads) throws InterruptedException {
        int n = a.length;
        double[] parciais = new double[numThreads];
        Trabalhador[] ts = new Trabalhador[numThreads];
        int bloco = n / numThreads;

        for (int t = 0; t < numThreads; t++) {
            int inicio = t * bloco;
            int fim = (t == numThreads - 1) ? n : inicio + bloco; // a última pega o resto
            ts[t] = new Trabalhador(a, b, inicio, fim, parciais, t);
            ts[t].start();
        }
        double total = 0;
        for (int t = 0; t < numThreads; t++) {
            ts[t].join();
            total += parciais[t];
        }
        return total;
    }

    public static void main(String[] args) throws InterruptedException {
        int n = Integer.parseInt(args[0]);
        int numThreads = Integer.parseInt(args[1]);
        int reps = args.length > 2 ? Integer.parseInt(args[2]) : 5;

        Random rnd = new Random(42);
        double[] a = new double[n];
        double[] b = new double[n];
        for (int i = 0; i < n; i++) {
            a[i] = rnd.nextDouble();
            b[i] = rnd.nextDouble();
        }

        produtoEscalar(a, b, numThreads); // aquecimento da JVM (não medido)

        double[] tempos = new double[reps];
        double resultado = 0;
        for (int r = 0; r < reps; r++) {
            long ini = System.nanoTime();
            resultado = produtoEscalar(a, b, numThreads);
            tempos[r] = (System.nanoTime() - ini) / 1e6;
        }
        double soma = 0;
        for (double t : tempos) soma += t;
        double media = soma / reps;

        System.out.printf(java.util.Locale.US, "paralelo,%d,%d,%.4f,%.6f%n", n, numThreads, media, resultado);
    }
}
