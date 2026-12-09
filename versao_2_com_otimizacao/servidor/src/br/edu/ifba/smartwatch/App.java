package br.edu.ifba.smartwatch;

import br.edu.ifba.smartwatch.impl.MonitoramentoCadenciaImpl;
import br.edu.ifba.smartwatch.monitor.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class App {
    private static final int QTD_DISPOSITIVOS = 10;
    private static final int PORTA = Integer.getInteger("smartwatch.porta", 8080);
    private static Smartwatch[] resultados = new Smartwatch[QTD_DISPOSITIVOS];
    private static int finalizados;
    private static final OperacoesMonitoramento monitor = new MonitoramentoCadenciaImpl();

    /** O(1) por conexão aceita (sem contar a espera de rede); servidor contínuo. */
    public static void main(String[] args) throws Exception {
        try (ServerSocket servidor = new ServerSocket(PORTA)) {
            System.out.println("SERVIDOR V2 — porta " + PORTA + " — aguardando 10 relógios");
            while (true) {
                Socket cliente = servidor.accept();
                new Thread(() -> receberDados(cliente)).start();
            }
        }
    }

    /** O(R) tempo por conexão para R leituras transmitidas de tamanho limitado,
     *  O(W) espaço de dados; W=20. O tempo de espera da rede é separado. */
    private static void receberDados(Socket socket) {
        try (Socket conexao = socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(conexao.getInputStream(), StandardCharsets.UTF_8))) {
            String linha;
            Smartwatch sw = null;
            while ((linha = in.readLine()) != null) {
                String[] campos = linha.split(",", -1);
                if (linha.startsWith("FIM_")) {
                    if (campos.length != 3 || sw == null) {
                        throw new IllegalArgumentException("Use FIM_id,totalTriades,totalLeituras (cliente V2)");
                    }
                    int id = Integer.parseInt(campos[0].substring(4).trim());
                    if (id != sw.getId()) throw new IllegalArgumentException("ID final incompatível");
                    sw.finalizar(Long.parseLong(campos[1].trim()), Long.parseLong(campos[2].trim()));
                    registrarFinalizacao(sw);
                    return;
                }
                if (campos.length != 3) throw new IllegalArgumentException("Use id,cadencia,minuto");
                int id = Integer.parseInt(campos[0].trim());
                int cadencia = Integer.parseInt(campos[1].trim());
                int minuto = Integer.parseInt(campos[2].trim());
                if (id < 1 || id > QTD_DISPOSITIVOS) throw new IllegalArgumentException("ID deve estar entre 1 e 10");
                if (sw == null) sw = new Smartwatch(id);
                if (id != sw.getId()) throw new IllegalArgumentException("Uma conexão por relógio");
                sw.registrar(cadencia, minuto);
            }
            System.err.println("Conexão encerrada sem resumo FIM válido.");
        } catch (Exception e) {
            System.err.println("Erro na comunicação: " + e.getMessage());
        }
    }

    /** O(1) por conclusão, exceto a última: O(M*W^2) para apresentar a rodada.
     *  Sincronização evita incremento perdido e duplicação de ID numa rodada. */
    private static synchronized void registrarFinalizacao(Smartwatch sw) {
        int pos = sw.getId()-1;
        if (resultados[pos] != null) {
            System.err.println("Resumo duplicado ignorado: " + sw.getId());
            return;
        }
        resultados[pos] = sw;
        finalizados++;
        System.out.printf("[FIM] Relógio %d (%d/%d)%n", sw.getId(), finalizados, QTD_DISPOSITIVOS);
        if (finalizados == QTD_DISPOSITIVOS) {
            apresentar(resultados);
            resultados = new Smartwatch[QTD_DISPOSITIVOS];
            finalizados = 0;
            System.out.println("RODADA CONCLUÍDA — pronto para nova rodada.");
        }
    }

    /** O(M*W^2) tempo e O(W) espaço auxiliar. W=20 e M=10 fixos. */
    private static void apresentar(Smartwatch[] dispositivos) {
        monitor.imprimirDispositivos(dispositivos);
        monitor.imprimirLeituras(dispositivos);
        System.out.println("=== TRÍADES CALCULADAS NO CLIENTE ===");
        for (Smartwatch sw : dispositivos) {
            System.out.printf("Relógio %d | tríades=%d | diagnóstico=%s%n",
                sw.getId(), sw.getTotalTriades(), monitor.classificar(sw.getTotalTriades()));
        }
        monitor.ordenarLeiturasCrescente(dispositivos);
    }
}
