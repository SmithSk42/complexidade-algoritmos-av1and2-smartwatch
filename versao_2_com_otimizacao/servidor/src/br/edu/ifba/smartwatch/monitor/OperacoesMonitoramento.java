package br.edu.ifba.smartwatch.monitor;

/** Operações do servidor V2. A análise de tríades pertence ao cliente. */
public interface OperacoesMonitoramento {
    /** O(M), M dispositivos. */
    void imprimirDispositivos(Smartwatch[] dispositivos);
    /** O(M * W), W tamanho máximo da fila. */
    void imprimirLeituras(Smartwatch[] dispositivos);
    /** O(M * W^2), W=20 fixo. */
    void ordenarLeiturasCrescente(Smartwatch[] dispositivos);
    /** O(1), classificação a partir do total fornecido pelo cliente. */
    NivelDesgaste classificar(long totalTriades);
}
