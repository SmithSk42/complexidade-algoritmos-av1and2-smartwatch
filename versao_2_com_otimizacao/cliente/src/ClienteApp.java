import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ClienteApp {
    /** O(N+T) no domínio fixo e CSV já ordenado; O(N log N+T) se precisar
     * ordenar, ou O(sum(n_i²)) adicional no fallback das tríades.
     * N=total de linhas, T=10, n_i=leituras de cada dispositivo. */
    public static void main(String[] args) throws Exception {
        String caminhoCSV = args.length > 0 ? args[0] : "dados/cadencia_sensores.csv";
        Map<Integer, List<String>> dadosPorRelogio = lerDadosDoCSV(caminhoCSV);
        System.out.println("Iniciando simulação OTIMIZADA (V2) dos Smartwatches...");
        List<SmartwatchThread> tarefas = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();
        long inicio = System.nanoTime();
        for (int id = 1; id <= 10; id++) {
            SmartwatchThread tarefa = new SmartwatchThread(id, dadosPorRelogio.get(id));
            Thread thread = new Thread(tarefa);
            tarefas.add(tarefa);
            threads.add(thread);
            thread.start();
        }
        for (Thread t : threads) t.join();
        long tempoTotalMs = (System.nanoTime() - inicio) / 1_000_000;
        long totalEnviados = 0, totalDescartados = 0, totalAlertas = 0, totalTriades = 0;
        for (SmartwatchThread tarefa : tarefas) {
            if (!tarefa.isConcluido()) throw new IllegalStateException("Envio incompleto; confira o servidor.");
            totalEnviados += tarefa.getPacotesEnviados();
            totalDescartados += tarefa.getPacotesDescartados();
            totalAlertas += tarefa.getAlertasCriticos();
            totalTriades = Math.addExact(totalTriades, tarefa.getTotalTriades());
        }
        long totalLidas = totalEnviados + totalDescartados;
        System.out.println("=== RELATÓRIO DO CLIENTE OTIMIZADO (VERSÃO 2) ===");
        System.out.println(" Tempo total de simulação : " + tempoTotalMs + " ms");
        System.out.println(" Total de leituras no CSV : " + totalLidas);
        System.out.println(" Pacotes enviados         : " + totalEnviados);
        System.out.printf(" Pacotes descartados      : %d (%.1f%% de leituras não transmitidas)%n", totalDescartados, totalDescartados*100.0/totalLidas);
        System.out.println(" Altas oscilações (borda) : " + totalAlertas);
        System.out.println(" Tríades (todos os dados) : " + totalTriades);
        System.out.println("Envios locais concluídos; confira RODADA CONCLUÍDA no servidor.");
    }

    /** O(N) tempo esperado no agrupamento; O(N) memória. A ordenação manual
     * é O(N log N) no pior caso e O(N) para verificar arquivo já cronológico. */
    private static Map<Integer, List<String>> lerDadosDoCSV(String caminho) throws Exception {
        Map<Integer, List<String>> mapa = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(caminho))) {
            if (br.readLine() == null) throw new IllegalArgumentException("CSV vazio");
            String linha;
            while ((linha = br.readLine()) != null) {
                String[] c = linha.split(",", -1);
                if (c.length != 3) throw new IllegalArgumentException("CSV exige três colunas: " + linha);
                int id = Integer.parseInt(c[0].trim()), spm = Integer.parseInt(c[1].trim()), minuto = Integer.parseInt(c[2].trim());
                if (id < 1 || id > 10 || spm < 0 || minuto <= 0) throw new IllegalArgumentException("Leitura inválida: " + linha);
                mapa.putIfAbsent(id, new ArrayList<>());
                mapa.get(id).add(id + "," + spm + "," + minuto);
            }
        }
        for (int id = 1; id <= 10; id++) {
            List<String> leituras = mapa.get(id);
            if (leituras == null || leituras.isEmpty()) throw new IllegalArgumentException("CSV sem relógio " + id);
            boolean ordenado = true;
            for (int i = 1; i < leituras.size(); i++) if (minuto(leituras.get(i-1)) > minuto(leituras.get(i))) ordenado = false;
            if (!ordenado) ordenarCronologicamente(leituras);
            for (int i = 1; i < leituras.size(); i++) if (minuto(leituras.get(i-1)) >= minuto(leituras.get(i))) throw new IllegalArgumentException("Minuto duplicado no relógio " + id);
        }
        return mapa;
    }
    /** O(1) para os campos inteiros de tamanho limitado. */
    private static int minuto(String linha) { return Integer.parseInt(linha.substring(linha.lastIndexOf(',') + 1)); }
    /** O(n log n) tempo, O(n) espaço. Merge Sort manual, sem biblioteca de ordenação. */
    private static void ordenarCronologicamente(List<String> dados) {
        String[] v = new String[dados.size()];
        for (int i = 0; i < v.length; i++) v[i] = dados.get(i);
        mergeSort(v, new String[v.length], 0, v.length);
        for (int i = 0; i < v.length; i++) dados.set(i, v[i]);
    }
    /** O(n log n), O(log n) pilha, além do vetor auxiliar compartilhado. */
    private static void mergeSort(String[] v, String[] aux, int inicio, int fim) {
        if (fim - inicio < 2) return;
        int meio = inicio + (fim-inicio)/2;
        mergeSort(v, aux, inicio, meio);
        mergeSort(v, aux, meio, fim);
        int a = inicio, b = meio;
        for (int k = inicio; k < fim; k++) {
            if (b >= fim || (a < meio && minuto(v[a]) <= minuto(v[b]))) aux[k] = v[a++];
            else aux[k] = v[b++];
        }
        for (int k = inicio; k < fim; k++) v[k] = aux[k];
    }
}
