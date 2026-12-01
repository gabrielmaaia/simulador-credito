#!/usr/bin/env python3
"""HISTORICO: demonstra o incremento v0.3.0 (sem fontes externas, resiliencia ou idempotencia).

Este arquivo fica como registro do estado da v0.3.0 e NAO e executado na v1.0.0: ele espera a
API sem Idempotency-Key. Para validar o projeto final use scripts/validar-jornada.sh e
scripts/validar-resiliencia.sh.
"""
import argparse
import json
import uuid
from datetime import datetime, timezone
from decimal import Decimal
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--base-url', default='http://localhost:8080')
args = parser.parse_args()
base = args.base_url.rstrip('/')
root = Path(__file__).resolve().parents[1]
results = []


def call(name, method, path, payload=None, expected=200):
    body = None if payload is None else json.dumps(payload).encode()
    request = Request(base + path, data=body, method=method,
                      headers={'Content-Type': 'application/json', 'Accept': 'text/html' if path == '/' else 'application/json'})
    try:
        response = urlopen(request, timeout=15)
    except HTTPError as error:
        response = error
    with response:
        status = response.status
        raw = response.read().decode()
        headers = dict(response.headers.items())
    try:
        data = json.loads(raw)
    except json.JSONDecodeError:
        data = raw
    assert status == expected, f'{name}: {status}, esperado {expected}: {data}'
    results.append({'cenario': name, 'metodo': method, 'caminho': path, 'http': status, 'resposta': data})
    print(f'{name}: HTTP {status}')
    return data, headers


health, _ = call('Health UP', 'GET', '/actuator/health')
assert health['status'] == 'UP'
page, _ = call('Tela com botao Avaliar', 'GET', '/')
assert 'avaliar-button' in page and 'avaliacao-razoes' in page
case = {'nome': 'Pessoa Sintetica do Caso 35%', 'cpf': '00000000000', 'idade': 30,
        'rendaMensal': 1000, 'valorSolicitado': 1050, 'parcelas': 3}
for policy, decision, limit in [('CONSERVADORA', 'RECUSADA', '0.30'), ('FLEXIVEL', 'APROVADA', '0.40')]:
    proposal, _ = call('Cadastrar caso 35% ' + policy, 'POST', '/propostas',
                       dict(case, politica=policy), 201)
    assert proposal['status'] == 'CADASTRADA' and proposal['ultimaAvaliacao'] is None
    evaluation, headers = call('Avaliar pela API ' + policy, 'POST',
                               '/propostas/' + proposal['id'] + '/avaliacoes', expected=201)
    assert evaluation['decisao'] == decision and evaluation['politica'] == policy
    assert evaluation['propostaId'] == proposal['id'] and evaluation['razoes']
    assert Decimal(str(evaluation['parcelaEstimada'])) == Decimal('350')
    assert Decimal(str(evaluation['comprometimentoRenda'])) == Decimal('0.35')
    assert Decimal(str(evaluation['limiteComprometimento'])) == Decimal(limit)
    assert evaluation['tempoProcessamentoMs'] >= 0
    assert headers.get('Location', headers.get('location')) == '/avaliacoes/' + evaluation['id']
    saved, _ = call('Consultar avaliacao salva ' + policy, 'GET', '/avaliacoes/' + evaluation['id'])
    assert saved == evaluation
    reread, _ = call('Consultar proposta ja avaliada ' + policy, 'GET', '/propostas/' + proposal['id'])
    assert reread['status'] == decision and reread['ultimaAvaliacao'] == evaluation
    repeated, _ = call('Nova avaliacao sem idempotencia ' + policy, 'POST',
                        '/propostas/' + proposal['id'] + '/avaliacoes', expected=201)
    assert repeated['id'] != evaluation['id']
    original, _ = call('Snapshot original preservado ' + policy, 'GET', '/avaliacoes/' + evaluation['id'])
    assert original == evaluation

spec, _ = call('OpenAPI v0.3.0', 'GET', '/v3/api-docs')
assert spec['info']['version'] == '0.3.0'
assert set(spec['paths']) == {'/propostas', '/propostas/{id}', '/propostas/{id}/avaliacoes', '/avaliacoes/{id}'}
call('Avaliar proposta inexistente', 'POST', '/propostas/' + str(uuid.uuid4()) + '/avaliacoes', expected=404)
call('Consultar avaliacao inexistente', 'GET', '/avaliacoes/' + str(uuid.uuid4()), expected=404)
call('UUID malformado na avaliacao', 'POST', '/propostas/abc/avaliacoes', expected=400)
call('UUID malformado na consulta', 'GET', '/avaliacoes/abc', expected=400)
invalid = dict(case, nome='', idade=17, parcelas=0, politica='CONSERVADORA')
call('Cadastro invalido preservado', 'POST', '/propostas', invalid, 400)
(root / 'docs/resultados-http-v0.3.0.json').write_text(json.dumps({
    'versao': '0.3.0', 'executadoEm': datetime.now(timezone.utc).isoformat(),
    'etapa': 'API aplica politicas, salva e consulta decisao e razoes', 'resultados': results,
}, ensure_ascii=False, indent=2) + '\n')
print('Fluxo completo confirmado: RECUSADA/APROVADA, politica, motivos e ultima avaliacao persistidos no H2.')
