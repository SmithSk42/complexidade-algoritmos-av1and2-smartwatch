# Cliente V2 — integração com servidor otimizado

Executar a partir da raiz do repositório, com servidor V2 ligado:

```bash
mkdir -p /tmp/smartwatch-cliente-v2
javac -encoding UTF-8 -d /tmp/smartwatch-cliente-v2 versao_2_com_otimizacao/cliente/src/*.java
java -cp /tmp/smartwatch-cliente-v2 ClienteApp
```

O CSV comum às duas versões é `dados/cadencia_sensores.csv`. A V2 valida IDs de 1 a 10, minutos positivos e sem duplicação por relógio e ordena manualmente por minuto quando necessário. Para comparar com a V1, mantenha o arquivo já em ordem cronológica por relógio.

## Otimizações e preservação de resultados

- Uma thread por smartwatch; filtragem de 5 SPM em relação à última leitura enviada; a primeira sempre é transmitida. Oscilações de pelo menos 20 SPM continuam contabilizadas localmente, sem confundi-las com tríades.
- Para cada instante central j, conta A inícios válidos anteriores e B finais válidos posteriores; A*B é o número exato de tríades com centro j. As frequências à esquerda/direita são atualizadas sem excluir leituras da análise. Condições originais: t1<t2<t3, cadência[t1]>=180, queda>=30 e subida>=35.
- Para N leituras de cada dispositivo, o cálculo custa O(N*K), K=301 valores (0 a 300 SPM), portanto O(N) nesse domínio fixo, e O(K) de memória auxiliar do contador. Para valores fora dele, usa contagem exata O(N²). O cliente armazena o CSV em O(N) por dispositivo; ordenação cronológica manual quando necessária custa O(N log N). O servidor não recalcula tríades.
- Protocolo: `id,cadencia,minuto` e `FIM_id,totalTriades,totalLeiturasOriginais`. Servidor mantém as últimas 20 amostras transmitidas e classifica as tríades: 0 estável; 1–500 moderado; >500 crítico. Trata-se de classificação simulada, não diagnóstico médico.
- Relatório mede leituras não transmitidas (não bytes poupados), tempo da simulação e alertas locais. O intervalo padrão permanece 100 ms por envio. A análise de complexidade não deve ser confundida com esse atraso artificial.

## Teste das duas versões

Com Java 21, Python 3 e porta 8080 livre, da raiz do repositório:

```bash
python3 versao_2_com_otimizacao/cliente/teste_integracao.py
```

O teste compila clientes e servidores, executa V1 e V2 sequencialmente sobre um cenário controlado e sobre o CSV do repositório, e compara os dez diagnósticos, totais de tríades, contagens de transmissão, fila recente e ordenação. Os tempos incluem comunicação e atrasos simulados; não são benchmark isolado do algoritmo. Não execute as versões simultaneamente na mesma porta.
