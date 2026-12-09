import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ClienteApp {

    // Complexidade Global O(N + T), onde N é o número de linhas do CSV e T é o número de relógios (Threads) adisparadas
    public static void main(String[] args) {
        // Caminho do CSV considerando que você roda o projeto pela raiz do VS Code
        String caminhoCSV = "dados/cadencia_sensores.csv"; 
        Map<Integer, List<String>> dadosPorRelogio = lerDadosDoCSV(caminhoCSV);

        if (dadosPorRelogio.isEmpty()) {
            System.err.println("Nenhum dado encontrado! Verifique se o caminho do CSV está correto.");
            return;
        }

        System.out.println("Iniciando simulação OTIMIZADA (V2) dos Smartwatches...");

        List<SmartwatchThread> tarefas = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();

        long inicio = System.currentTimeMillis();

        // Complexidade O(T) onde T é o número de relógios (Threads)
        for (Map.Entry<Integer, List<String>> entry : dadosPorRelogio.entrySet()) {
            int idRelogio = entry.getKey();
            List<String> dados = entry.getValue();

            SmartwatchThread tarefa = new SmartwatchThread(idRelogio, dados);
            Thread relogioThread = new Thread(tarefa);

            tarefas.add(tarefa);
            threads.add(relogioThread);
            relogioThread.start();
        }

        // Aguarde todas as threads finalizarem o enviio - O(T)
        for (Thread t : threads){
            try{
                t.join();
            } catch (InterruptedException e){
                System.err.println("Thread interrompida: " + e.getMessage());
                Thread.currentThread().interrupt();
            }
        }

        long tempoTotalMs = System.currentTimeMillis() - inicio;

        // Consolidação das métricas de economia de rede - O(T)
        int totalEnviados = 0;
        int totalDescartados = 0;
        int totalAlertas = 0;

        for (SmartwatchThread tarefa : tarefas) {
            totalEnviados += tarefa.getPacotesEnviados();
            totalDescartados += tarefa.getPacotesDescartados();
            totalAlertas += tarefa.getAlertasCriticos();
        }

        int totalLidas = totalEnviados + totalDescartados;
        double percentualEconomia = (totalLidas > 0) ? (totalDescartados * 100.0 / totalLidas) : 0.0;

        System.out.println("\n====================================================================");
        System.out.println("             RELATÓRIO DO CLIENTE OTIMIZADO (VERSÃO 2)              ");
        System.out.println("====================================================================");
        System.out.println(" Tempo total de simulação : " + tempoTotalMs + " ms");
        System.out.println(" Total de leituras no CSV : " + totalLidas);
        System.out.println(" Pacotes enviados         : " + totalEnviados);
        System.out.println(" Pacotes descartados      : " + totalDescartados
                + String.format(" (%.1f%% de economia na rede)", percentualEconomia));
        System.out.println(" Altas oscilações (borda) : " + totalAlertas);
        System.out.println("====================================================================");
    }

    // Complexidade: O(N), onde N é o total de linhas do arquivo CSV.
    // Operações de HashMap (putIfAbsent / get) e ArrayList (add) são O(1) amortizado.
    private static Map<Integer, List<String>> lerDadosDoCSV(String caminho) {
        Map<Integer, List<String>> mapaDados = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(caminho))) {
            String linha;
            br.readLine(); // Pula o cabeçalho
            while ((linha = br.readLine()) != null) {
                String[] colunas = linha.split(",");
                if (colunas.length < 3) continue;

                int idRelogio = Integer.parseInt(colunas[0].trim());
                mapaDados.putIfAbsent(idRelogio, new ArrayList<>());
                mapaDados.get(idRelogio).add(linha);
            }
        } catch (IOException e) {
            System.err.println("Erro ao ler o CSV: " + e.getMessage());
            System.err.println("DICA: Se der erro de caminho, tente usar caminho absoluto ou verificar a pasta raiz.");
        }
        return mapaDados;
    }
}
                