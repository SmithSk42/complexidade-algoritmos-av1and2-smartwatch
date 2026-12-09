import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;

public class SmartwatchThread implements Runnable {
    private int idRelogio;
    private List<String> dadosParaEnviar;
    
    // Configurações da rede (localhost e porta 8080 que definimos no Servidor)
    private static final String IP_SERVIDOR = "127.0.0.1";
    private static final int PORTA_SERVIDOR = 8080;

    // Parâmetros de otimização na borda (ajustável de acordo a variação do CSV)
    private static final int OSCILACAO_MINIMA_ENVIO = 5; // SPM mínimo de variação para justificar envio
    private static final int LIMIAR_ALTA_OSCILACAO = 20; // Queda/subida brusca

    //Estado local O(1) e métricas para comparativo v1 vs. V2
    private  Integer ultimaCadenciaEnviada = null;
    private int pacotesEnviados = 0;
    private int pacotesDescartados = 0;
    private int alertasCriticos = 0;

    // Complexidade: O(1)
    public SmartwatchThread(int idRelogio, List<String> dadosParaEnviar) {
        this.idRelogio = idRelogio;
        this.dadosParaEnviar = dadosParaEnviar;
    }

    @Override
    // Complexidade O(L) onde L é a quantidade de linhas de dados lidas deste relógio
    public void run() {
        try (Socket socket = new Socket(IP_SERVIDOR, PORTA_SERVIDOR);
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {
            
            System.out.println("Relógio " + idRelogio + " conectado ao servidor.");

            for (String dado : dadosParaEnviar) {
                String[] colunas = dado.split(",");
                if(colunas.length < 3) continue;

                int cadenciaAtual = Integer.parseInt(colunas[1].trim());

                // Primeira leitura sempre é enviada para estabelecer a referencia inicial - )(1)
                if (ultimaCadenciaEnviada == null){
                    ultimaCadenciaEnviada = cadenciaAtual;
                    out.println(dado.trim() + ",0");
                    pacotesEnviados++;
                    Thread.sleep(100);
                    continue;
                }

                // Calculo de variação em O(1)
                int variacao = Math.abs(cadenciaAtual - ultimaCadenciaEnviada);

                if (variacao >= OSCILACAO_MINIMA_ENVIO){
                    int flagAlerta = (variacao >= LIMIAR_ALTA_OSCILACAO) ? 1 : 0;

                    if(flagAlerta == 1){
                        alertasCriticos++;
                        System.out.println("[Relógio " + idRelogio + "] ALTA OSCILAÇÃO detectada na borda! ("
                            + ultimaCadenciaEnviada + " -> " + cadenciaAtual + " SPM | Δ=" + variacao + ")");
                    }

                    ultimaCadenciaEnviada = cadenciaAtual;
                    out.println(dado.trim() + "," + flagAlerta);
                    pacotesEnviados++;

                    // Simula o intervalo entre transmissões na rede
                    Thread.sleep(100);
                } else {
                    pacotesDescartados++;
                    System.out.println("[Relógio " + idRelogio + "] Pacote descartado na borda ("
                        + ultimaCadenciaEnviada + " -> " + cadenciaAtual + " SPM | Δ=" + variacao + ")");
                }
            }

            // Flag que avisa ao servidor que este relógio concluiu o percurso
            out.println("FIM_" + idRelogio); 
            
        } catch (Exception e) {
            System.err.println("Erro no Relógio " + idRelogio + " (Servidor está ligado?): " + e.getMessage());
        }
    }

    // Complexidade O(1)
    public int getPacotesEnviados() {
        return pacotesEnviados;
    }

    // Complexidade O(1)
    public int getPacotesDescartados() {
        return pacotesDescartados;
    }

    // Complexidade O(1)
    public int getAlertasCriticos() {
        return alertasCriticos;
    }
}