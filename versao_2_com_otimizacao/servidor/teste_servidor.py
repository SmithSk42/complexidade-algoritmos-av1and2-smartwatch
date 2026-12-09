"""Teste de integração do servidor; não substitui o cliente Java da dupla."""
import concurrent.futures, pathlib, socket, subprocess, tempfile, time
ROOT = pathlib.Path(__file__).resolve().parent

def dados(i):
    if i == 1: return [150] * 30
    if i == 2: return [185, 140, 190]
    return [185, 140, 190] * 12

def enviar(i, porta):
    v = dados(i)
    total = sum(v[a] >= 180 and v[a]-v[b]>=30 and v[c]-v[b]>=35
                for a in range(len(v)) for b in range(a+1,len(v)) for c in range(b+1,len(v)))
    enviados = []
    for minuto, cadencia in enumerate(v,1):
        if not enviados or abs(cadencia-enviados[-1][1])>=2:
            enviados.append((minuto,cadencia))
    with socket.create_connection(('127.0.0.1',porta),timeout=5) as s:
        s.sendall((''.join(f'{i},{c},{m}\n' for m,c in enviados)+f'FIM_{i},{total},{len(v)}\n').encode())
    return total, enviados

with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(['javac','-encoding','UTF-8','-d',tmp,*map(str,(ROOT/'src').rglob('*.java'))],check=True)
    with socket.socket() as reserva:
        reserva.bind(('127.0.0.1',0)); porta=reserva.getsockname()[1]
    caminho_log=pathlib.Path(tmp)/'servidor.log'
    with caminho_log.open('wb') as log:
        p=subprocess.Popen(['java',f'-Dsmartwatch.porta={porta}','-cp',tmp,'br.edu.ifba.smartwatch.App'],stdout=log,stderr=subprocess.STDOUT)
        def ler():
            return caminho_log.read_text(encoding='utf-8')
        try:
            for _ in range(100):
                if 'aguardando 10' in ler(): break
                if p.poll() is not None: raise RuntimeError(ler())
                time.sleep(.05)
            else: raise RuntimeError('Servidor não iniciou')
            with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
                r=list(pool.map(lambda i: enviar(i, porta),range(1,11)))
            for _ in range(100):
                saida=ler()
                if 'RODADA CONCLUÍDA' in saida: break
                time.sleep(.05)
            else: raise RuntimeError(saida)
            for i,(total,env) in enumerate(r,1):
                diag='ESTAVEL' if total==0 else 'ALERTA_MODERADO' if total<=500 else 'RISCO_CRITICO_LESAO'
                assert f'Relógio {i} | tríades={total} | diagnóstico={diag}' in saida
                assert f'total={len(dados(i))} | recebidas={len(env)} | filtradas={len(dados(i))-len(env)} | fila={min(20,len(env))}' in saida
                assert f'Relógio {i}:'+''.join(f' [{m}:{c}]' for m,c in env[-20:]) in saida.splitlines()
                assert f'Relógio {i}:'+''.join(f' {c}' for c in sorted(c for m,c in env[-20:])) in saida.splitlines()
            print('OK: 10 conexões; contagens e 3 diagnósticos; filtro; fila de 20; ordem temporal e ordenação.')
        finally:
            p.terminate(); p.wait(timeout=5)
