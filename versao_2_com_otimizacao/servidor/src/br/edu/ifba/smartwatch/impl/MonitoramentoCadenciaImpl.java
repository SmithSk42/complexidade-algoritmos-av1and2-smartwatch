package br.edu.ifba.smartwatch.impl;

import br.edu.ifba.smartwatch.monitor.*;

public class MonitoramentoCadenciaImpl implements OperacoesMonitoramento {
    /** O(M), ou O(1) em N com M=10. */
    @Override public void imprimirDispositivos(Smartwatch[] dispositivos) {
        System.out.println("=== DISPOSITIVOS ===");
        for (Smartwatch sw : dispositivos) {
            System.out.printf("Relógio %d | Corredor_%d | total=%d | recebidas=%d | filtradas=%d | fila=%d%n",
                sw.getId(), sw.getId(), sw.getTotalLeituras(), sw.getRecebidas(),
                sw.getTotalLeituras()-sw.getRecebidas(), sw.getTamanho());
        }
    }
    /** O(M * W), espaço auxiliar O(1), W=20. */
    @Override public void imprimirLeituras(Smartwatch[] dispositivos) {
        System.out.println("=== LEITURAS RECENTES RECEBIDAS (ORDEM TEMPORAL) ===");
        for (Smartwatch sw : dispositivos) {
            System.out.print("Relógio " + sw.getId() + ":");
            for (int i=0; i<sw.getTamanho(); i++) {
                System.out.printf(" [%d:%d]", sw.getMinuto(i), sw.getCadencia(i));
            }
            System.out.println();
        }
    }
    /** O(M * W^2), espaço auxiliar O(W), W=20; O(M) em relação a M e independente de N.
     *  Insertion Sort manual em uma cópia, preservando a ordem temporal da fila. */
    @Override public void ordenarLeiturasCrescente(Smartwatch[] dispositivos) {
        System.out.println("=== LEITURAS RECENTES ORDENADAS ===");
        for (Smartwatch sw : dispositivos) {
            int[] vetor = new int[sw.getTamanho()];
            for (int i=0; i<vetor.length; i++) vetor[i] = sw.getCadencia(i);
            for (int i=1; i<vetor.length; i++) {
                int atual = vetor[i], j = i-1;
                while (j>=0 && vetor[j]>atual) { vetor[j+1]=vetor[j]; j--; }
                vetor[j+1]=atual;
            }
            System.out.print("Relógio " + sw.getId() + ":");
            for (int valor : vetor) System.out.print(" " + valor);
            System.out.println();
        }
    }
    /** O(1): mantém os mesmos limiares de diagnóstico da V1. */
    @Override public NivelDesgaste classificar(long totalTriades) {
        if (totalTriades>500) return NivelDesgaste.RISCO_CRITICO_LESAO;
        if (totalTriades>0) return NivelDesgaste.ALERTA_MODERADO;
        return NivelDesgaste.ESTAVEL;
    }
}
