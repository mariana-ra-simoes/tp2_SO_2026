import java.util.Random;

/**
 * Questão 1 - Produto escalar SEQUENCIAL.
 * Uso: java ProdutoEscalarSequencial <tamanho> [repeticoes]  (tempo = média das repetições)
 * Saída (CSV): versao,n,threads,tempo_ms,resultado
 */
public class ProdutoEscalarSequencial {

    static double produtoEscalar(double[] a, double[] b) {
        double soma = 0;
        for (int i = 0; i < a.length; i++) {
            soma += a[i] * b[i];
        }
        return soma;
    }

    public static void main(String[] args) {
        int n = Integer.parseInt(args[0]);
        int reps = args.length > 1 ? Integer.parseInt(args[1]) : 5;

        // Mesma semente da versão paralela: os vetores são idênticos
        Random rnd = new Random(42);
        double[] a = new double[n];
        double[] b = new double[n];
        for (int i = 0; i < n; i++) {
            a[i] = rnd.nextDouble();
            b[i] = rnd.nextDouble();
        }

        produtoEscalar(a, b); // aquecimento da JVM (não medido)

        double[] tempos = new double[reps];
        double resultado = 0;
        for (int r = 0; r < reps; r++) {
            long ini = System.nanoTime();
            resultado = produtoEscalar(a, b);
            tempos[r] = (System.nanoTime() - ini) / 1e6;
        }
        double soma = 0;
        for (double t : tempos) soma += t;
        double media = soma / reps;

        System.out.printf(java.util.Locale.US, "sequencial,%d,1,%.4f,%.6f%n", n, media, resultado);
    }
}
