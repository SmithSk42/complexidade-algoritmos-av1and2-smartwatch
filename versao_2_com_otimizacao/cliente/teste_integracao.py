"""Executar da raiz do repositório com Java e Python 3. Porta 8080 livre."""
import csv, pathlib, re, subprocess, tempfile, time, sys, os, socket
ROOT = pathlib.Path.cwd()
PORTA = int(os.environ.get("SMARTWATCH_TEST_PORT", "8080"))
with socket.socket() as s:
    s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    try: s.bind(("127.0.0.1", PORTA))
    except OSError as e: raise SystemExit(f"Porta {PORTA} ocupada. Encerre o servidor que está rodando e repita o teste.") from e

def compilar(pasta, destino):
    arquivos = list((pasta / 'src').rglob('*.java'))
    if not arquivos: raise RuntimeError(f'Fontes ausentes: {pasta}')
    subprocess.run(['javac','-encoding','UTF-8','-d',str(destino),*map(str,arquivos)],check=True)

def esperar(log, marca, proc, limite=30):
    fim = time.monotonic()+limite
    while time.monotonic()<fim:
        texto=log.read_text(encoding='utf-8')
        if proc.poll() is not None or 'Address already in use' in texto: raise RuntimeError(texto)
        if marca in texto: return texto
        time.sleep(.05)
    raise RuntimeError(f'Marca ausente: {marca}\n'+log.read_text(encoding='utf-8')[-2000:])

def executar(v, pasta, arquivo, tmp):
    server=tmp/f'server{v}'; client=tmp/f'client{v}'
    compilar(pasta/'servidor',server); compilar(pasta/'cliente',client)
    work=tmp/f'work{v}'; (work/'dados').mkdir(parents=True)
    (work/'dados/cadencia_sensores.csv').write_bytes(arquivo.read_bytes())
    log=tmp/f'v{v}.log'
    with log.open('wb') as f:
        p=subprocess.Popen(['java',f'-Dsmartwatch.porta={PORTA}','-cp',str(server),'br.edu.ifba.smartwatch.App'],stdout=f,stderr=subprocess.STDOUT)
        try:
            esperar(log,'SERVIDOR INICIADO' if v==1 else 'aguardando 10',p,10)
            t=time.monotonic()
            r=subprocess.run(['java',f'-Dsmartwatch.porta={PORTA}','-cp',str(client),'ClienteApp'],cwd=work,capture_output=True,text=True,timeout=180,check=True)
            saida=esperar(log,'Servidor pronto para uma nova rodada' if v==1 else 'RODADA CONCLUÍDA',p)
            tempo=time.monotonic()-t
            if r.stderr or 'Erro na comunicação' in saida: raise RuntimeError(r.stderr+saida[-2000:])
            padrao=(r'Dispositivo (\d+) \| Tríades O\(N\^3\) detectadas: (\d+) \| Diagnóstico: (\w+)' if v==1 else r'Relógio (\d+) \| tríades=(\d+) \| diagnóstico=(\w+)')
            res={int(i):(int(n),diag) for i,n,diag in re.findall(padrao,saida)}
            if len(res)!=10: raise RuntimeError('Não foram encontrados 10 diagnósticos.\n'+saida[-2000:])
            return res,saida,tempo
        finally:
            p.terminate()
            try: p.wait(timeout=5)
            except subprocess.TimeoutExpired: p.kill();p.wait()

def comparar(arquivo,tmp):
    tmp.mkdir(); dados={i:[] for i in range(1,11)}
    with arquivo.open(newline='') as f:
        reader=csv.reader(f);next(reader)
        for i,c,m in reader: dados[int(i)].append((int(m),int(c)))
    for i,v in dados.items():
        if not v or any(a[0]>=b[0] for a,b in zip(v,v[1:])): raise RuntimeError(f'CSV de comparação fora de ordem: relógio {i}. Ordene o dataset para ambas as versões.')
    a,_,t1=executar(1,ROOT/'versao_1_sem_otimizacao',arquivo,tmp)
    b,log,t2=executar(2,ROOT/'versao_2_com_otimizacao',arquivo,tmp)
    assert a==b, f'Diagnósticos divergentes: {a} != {b}'
    n=r=0
    for i,v in dados.items():
        enviados=[]
        for m,c in v:
            if not enviados or abs(c-enviados[-1][1])>=5: enviados.append((m,c))
        n+=len(v);r+=len(enviados)
        assert f'Relógio {i} | Corredor_{i} | total={len(v)} | recebidas={len(enviados)} | filtradas={len(v)-len(enviados)} | fila={min(20,len(enviados))}' in log
        assert f'Relógio {i}:'+''.join(f' [{m}:{c}]' for m,c in enviados[-20:]) in log.splitlines()
        assert f'Relógio {i}:'+''.join(f' {c}' for c in sorted(c for _,c in enviados[-20:])) in log.splitlines()
    print(f'OK {arquivo.name}: 10 dispositivos; tríades, diagnósticos, filas e ordenação conferidos.')
    print(f'V1: {n} leituras; V2: {r} transmitidas; {n-r} descartadas ({100*(n-r)/n:.1f}%).')
    print(f'Tríades totais: {sum(x[0] for x in a.values())}; diagnósticos: {a}')
    print(f'Tempo de rodada (inclui transmissão): V1={t1:.2f}s; V2={t2:.2f}s.',flush=True)
    return a

with tempfile.TemporaryDirectory() as d:
    tmp=pathlib.Path(d); fixture=tmp/'cenario_tres_diagnosticos.csv'
    with fixture.open('w',newline='') as f:
        w=csv.writer(f);w.writerow(['id_relogio','cadencia_spm','minuto'])
        for i in range(1,11):
            v=[150]*30 if i==1 else [185,185,140,190] if i==2 else [185,140,190]*12
            for m,c in enumerate(v,1): w.writerow([i,c,m])
    res=comparar(fixture,tmp/'fixture')
    assert {x[1] for x in res.values()}=={'ESTAVEL','ALERTA_MODERADO','RISCO_CRITICO_LESAO'}
    if '--somente-cenario' not in sys.argv: comparar(ROOT/'dados/cadencia_sensores.csv',tmp/'real')
print('TESTES DE INTEGRAÇÃO APROVADOS.')
