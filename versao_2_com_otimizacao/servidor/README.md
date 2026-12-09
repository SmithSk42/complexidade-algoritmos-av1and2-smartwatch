# Servidor otimizado — Avaliação II

Projeto somente do servidor, separado da V1. Java 21, sem dependências externas.

## Executar no Linux Mint

Na raiz desta pasta:

```sh
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name '*.java')
java -cp out br.edu.ifba.smartwatch.App
```

No shell fish, substitua `$(find src -name '*.java')` por `(find src -name '*.java')` se necessário. Não execute V1 e V2 simultaneamente na porta 8080.

## Contrato de integração com o cliente V2 (proposta)

- TCP, localhost:8080, uma conexão/thread por relógio, IDs inteiros 1 a 10.
- Ordenar os registros de cada relógio por minuto crescente antes de analisar/transmitir. O gerador embaralha as linhas; a V1 também precisa receber a mesma ordem cronológica para uma comparação justa.
- Analisar **todas** as leituras originais no cliente, incluindo as não enviadas, com as condições originais: t1<t2<t3, cadência[t1]>=180, cadência[t1]-cadência[t2]>=30, cadência[t3]-cadência[t2]>=35. Usar `long` para o total. O cliente pode implementar o algoritmo cúbico original ou otimização exata adicional.
- Enviar a primeira leitura e, depois, somente quando a diferença absoluta de cadência em relação à última leitura enviada for >=2 SPM (limiar proposto, ajustável em comum acordo).
- Linha de leitura permanece `id,cadencia,minuto`. O servidor conserva as últimas 20 leituras **transmitidas**, não todas as amostras brutas.
- Ao concluir, enviar `FIM_id,totalTriades,totalLeiturasOriginais`. Exemplo com três leituras: `FIM_1,1,3`.
- Um resumo por ID, e aguardar a conclusão de toda a rodada antes de iniciar outra. O servidor não envia respostas, como na V1. Se houver falha ou resumo inválido, reinicie a rodada/servidor.
- O cliente original, que envia apenas `FIM_1`, **não é compatível com este novo resumo**. O colega deve implementar o contrato; não há fallback que recalcule tríades no servidor.

## Complexidade

M dispositivos, N amostras originais por dispositivo, R amostras transmitidas por dispositivo (R<=N), W=20.
- Recepção: O(MR) no caso de R igual para todos, memória de dados O(MW).
- Fila circular: O(1) por inserção, sem deslocamento; contador e classificação O(1) por dispositivo.
- Exibição: O(MW). Ordenação manual por inserção: O(MW²), espaço auxiliar O(W), independente de N pois W é fixo.
- Consulta/apresentação final: O(MW²), equivalente a O(M) em relação a M, W fixo. O servidor não executa mais a análise cúbica.
- Complexidade global cliente-servidor depende do algoritmo escolhido para o cliente: deslocamento sozinho não reduz O(N³). Não se deve confundir tempo de transmissão e complexidade de computação.
- O servidor confia no resumo do cliente (simulação controlada). A classificação preserva os limiares da V1: 0 estável, 1–500 moderado, >500 crítico. A ordenação e exibição na V2 são da janela transmitida, não do histórico completo, conforme estratégia de fila exigida.

## Teste de integração isolado

Com Java e Python 3, execute `python3 teste_servidor.py` na raiz. O teste seleciona uma porta local livre; a execução normal continua usando 8080. O script compila e inicia o servidor temporariamente, envia dados de dez clientes de teste via TCP e verifica contagem, diagnóstico, ordenação e descarte da fila. Não é o cliente final do trabalho.
