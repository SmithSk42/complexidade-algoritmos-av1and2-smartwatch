import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class SmartwatchThread implements Runnable {
    private final int idRelogio;
    private final List<String> dadosParaEnviar;
    private static final String IP_SERVIDOR = "127.0.0.1";
    private static final int PORTA_SERVIDOR = Integer.getInteger("smartwatch.porta", 8080);
    private static final int INTERVALO_MS = Integer.getInteger("smartwatch.intervalo", 100);
    private static final int OSCILACAO_MINIMA_ENVIO = 5;
    private static final int LIMIAR_ALTA_OSCILACAO = 20;
    // Domínio rápido de cadência; valores fora dele usam algoritmo exato alternativo.
    private static final int MAX_SPM = 300;
    private int pacotesEnviados, pacotesDescartados, alertasCriticos;
    private long totalTriades;
    private boolean concluido;

    /** O(1): guarda a referência da lista cronológica. */
    public SmartwatchThread(int idRelogio, List<String> dadosParaEnviar) {
        this.idRelogio = idRelogio;
        this.dadosParaEnviar = dadosParaEnviar;
    }

    /** O(N*K), K=301 fixo (O(N)); memória auxiliar O(K).
     * Para cada instante central j, conta inícios válidos à esquerda e finais
     * válidos à direita. O produto conta todas as combinações t1<j<t3.
     * Em domínio maior, usa a alternativa O(N²), sem perder exatidão.
     */
    static long contarTriades(int[] cadencias) {
        long[] esquerda = new long[MAX_SPM + 1];
        long[] direita = new long[MAX_SPM + 1];
        for (int c : cadencias) {
            if (c < 0 || c > MAX_SPM) return contarTriadesQuadratico(cadencias);
            direita[c]++;
        }
        long total = 0;
        for (int c : cadencias) {
            direita[c]--; // exclui o instante central e mantém apenas o futuro
            long a = 0, b = 0;
            for (int v = Math.max(180, c + 30); v <= MAX_SPM; v++) a += esquerda[v];
            for (int v = c + 35; v <= MAX_SPM; v++) b += direita[v];
            total = Math.addExact(total, Math.multiplyExact(a, b));
            esquerda[c]++;
        }
        return total;
    }

    /** O(N²) tempo e O(1) espaço: fallback exato para cadências fora de 0..300. */
    private static long contarTriadesQuadratico(int[] v) {
        long total = 0;
        for (int j = 0; j < v.length; j++) {
            long a = 0, b = 0;
            for (int i = 0; i < j; i++) if (v[i] >= 180 && (long)v[i] - v[j] >= 30) a++;
            for (int k = j + 1; k < v.length; k++) if ((long)v[k] - v[j] >= 35) b++;
            total = Math.addExact(total, Math.multiplyExact(a, b));
        }
        return total;
    }

    /** O(N) para domínio fixo; O(N²) no fallback. Memória auxiliar O(N+K).
     * N leituras originais, R envios; espera artificial de R*INTERVALO_MS.
     * A análise usa TODAS as leituras antes de aplicar o limiar de transmissão. */
    @Override public void run() {
        try {
            int[] cadencias = new int[dadosParaEnviar.size()];
            for (int i = 0; i < cadencias.length; i++) {
                cadencias[i] = Integer.parseInt(dadosParaEnviar.get(i).split(",")[1].trim());
            }
            totalTriades = contarTriades(cadencias);
            try (Socket socket = new Socket(IP_SERVIDOR, PORTA_SERVIDOR);
                 PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
                System.out.println("Relógio " + idRelogio + " conectado ao servidor.");
                Integer ultima = null;
                for (int i = 0; i < cadencias.length; i++) {
                    int atual = cadencias[i];
                    long variacao = ultima == null ? 0 : Math.abs((long) atual - ultima);
                    if (ultima == null || variacao >= OSCILACAO_MINIMA_ENVIO) {
                        if (variacao >= LIMIAR_ALTA_OSCILACAO) alertasCriticos++;
                        // Preserva o protocolo de três campos do servidor V2.
                        out.println(dadosParaEnviar.get(i));
                        if (out.checkError()) throw new java.io.IOException("Falha no envio");
                        ultima = atual;
                        pacotesEnviados++;
                        Thread.sleep(INTERVALO_MS);
                    } else pacotesDescartados++;
                }
                out.println("FIM_" + idRelogio + "," + totalTriades + "," + cadencias.length);
                if (out.checkError()) throw new java.io.IOException("Falha no resumo final");
                concluido = true;
                System.out.printf("Relógio %d | tríades=%d | enviadas=%d | descartadas=%d | oscilações=%d%n",
                    idRelogio, totalTriades, pacotesEnviados, pacotesDescartados, alertasCriticos);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Relógio " + idRelogio + " interrompido.");
        } catch (Exception e) {
            System.err.println("Erro no relógio " + idRelogio + ": " + e.getMessage());
        }
    }

    /** O(1). */
    public int getPacotesEnviados() { return pacotesEnviados; }
    /** O(1). */
    public int getPacotesDescartados() { return pacotesDescartados; }
    /** O(1). */
    public int getAlertasCriticos() { return alertasCriticos; }
    /** O(1). */
    public long getTotalTriades() { return totalTriades; }
    /** O(1). Indica envio local concluído, não confirmação do servidor. */
    public boolean isConcluido() { return concluido; }
}
