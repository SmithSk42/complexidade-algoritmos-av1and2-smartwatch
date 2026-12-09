package br.edu.ifba.smartwatch.monitor;

/** Estado de um dispositivo: fila circular e resultado calculado pelo cliente. */
public class Smartwatch {
    public static final int LIMITE = 20;
    private final int id;
    private final int[] cadencias = new int[LIMITE];
    private final int[] minutos = new int[LIMITE];
    private int inicio, tamanho, ultimoMinuto;
    private long recebidas, totalLeituras, totalTriades;

    /** O(W) tempo e espaço, W=20 fixo; portanto O(1) em N. */
    public Smartwatch(int id) { this.id = id; }

    /** O(1): insere no fim ou substitui a posição mais antiga sem deslocar o vetor. */
    public void registrar(int cadencia, int minuto) {
        if (cadencia < 0 || minuto <= ultimoMinuto) {
            throw new IllegalArgumentException("Cadência inválida ou minuto fora de ordem");
        }
        int pos = (inicio + tamanho) % LIMITE;
        if (tamanho == LIMITE) {
            pos = inicio;
            inicio = (inicio + 1) % LIMITE;
        } else { tamanho++; }
        cadencias[pos] = cadencia;
        minutos[pos] = minuto;
        ultimoMinuto = minuto;
        recebidas++;
    }

    /** O(1): registra o resumo final; não recalcula tríades no servidor. */
    public void finalizar(long triades, long total) {
        if (triades < 0 || recebidas == 0 || total < recebidas) {
            throw new IllegalArgumentException("Resumo final inválido");
        }
        totalTriades = triades;
        totalLeituras = total;
    }

    /** O(1). */
    public int getId() { return id; }
    /** O(1). */
    public int getTamanho() { return tamanho; }
    /** O(1). */
    public long getRecebidas() { return recebidas; }
    /** O(1). */
    public long getTotalLeituras() { return totalLeituras; }
    /** O(1). */
    public long getTotalTriades() { return totalTriades; }
    /** O(1): acesso em ordem cronológica dentro da fila. */
    public int getCadencia(int indice) { return cadencias[(inicio + indice) % LIMITE]; }
    /** O(1): acesso em ordem cronológica dentro da fila. */
    public int getMinuto(int indice) { return minutos[(inicio + indice) % LIMITE]; }
}
