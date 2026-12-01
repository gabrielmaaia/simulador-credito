#!/usr/bin/env python3
"""Confere interface e API v0.2.0. Politicas sao testadas no Java, nao pelos endpoints."""
import argparse
import json
import uuid
from datetime import datetime, timezone
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--base-url', default='http://localhost:8080')
args = parser.parse_args()
base = args.base_url.rstrip('/')
root = Path(__file__).resolve().parents[1]
evidencias = []


def chamar(nome, metodo, caminho, payload=None, esperado=200):
    data = None if payload is None else json.dumps(payload).encode()
    request = Request(base + caminho, data=data, method=metodo,
                      headers={'Content-Type': 'application/json'})
    try:
        response = urlopen(request, timeout=15)
    except HTTPError as error:
        response = error
    with response:
        code = response.status
        raw = response.read().decode()
        headers = dict(response.headers.items())
    try:
        body = json.loads(raw)
    except json.JSONDecodeError:
        body = raw
    assert code == esperado, f'{nome}: HTTP {code}, esperado {esperado}; {body}'
    evidencias.append({'cenario': nome, 'metodo': metodo, 'caminho': caminho,
                       'http': code, 'resposta': body})
    print(f'{nome}: HTTP {code}')
    return body, headers


health, _ = chamar('Aplicacao e H2 iniciados', 'GET', '/actuator/health')
assert health['status'] == 'UP'
page, _ = chamar('Interface visual real', 'GET', '/')
assert 'proposta-form' in page and 'consulta-form' in page
assert 'CADASTRADA não significa APROVADO' in page
css, _ = chamar('CSS local', 'GET', '/styles.css')
assert '.workspace' in css
js, _ = chamar('JavaScript conectado a API', 'GET', '/app.js')
assert 'fetch(path' in js and 'innerHTML' not in js
entrada = json.loads((root / 'examples/proposta-valida.json').read_text())
proposta, headers = chamar('Cadastro persistido', 'POST', '/propostas', entrada, 201)
assert proposta['status'] == 'CADASTRADA'
uuid.UUID(proposta['id'])
assert headers.get('Location', headers.get('location')) == '/propostas/' + proposta['id']
consulta, _ = chamar('Consulta do mesmo UUID', 'GET', '/propostas/' + proposta['id'])
assert consulta == proposta
invalida = json.loads((root / 'examples/proposta-invalida.json').read_text())
erro, _ = chamar('DTO invalido', 'POST', '/propostas', invalida, 400)
assert erro['codigo'] == 'VALIDACAO' and len(erro['detalhes']) >= 3
chamar('UUID inexistente', 'GET', '/propostas/' + str(uuid.uuid4()), esperado=404)
chamar('UUID malformado', 'GET', '/propostas/abc', esperado=400)
spec, _ = chamar('Contrato OpenAPI preservado', 'GET', '/v3/api-docs')
assert set(spec['paths']) == {'/propostas', '/propostas/{id}'}
assert spec['info']['version'] == '0.2.0'
chamar('Avaliacao ainda nao integrada', 'POST', '/propostas/' + proposta['id'] + '/avaliacoes', esperado=404)
(root / 'docs').mkdir(exist_ok=True)
(root / 'docs/resultados-http-v0.2.0.json').write_text(json.dumps({
    'versao': '0.2.0', 'executadoEm': datetime.now(timezone.utc).isoformat(),
    'etapa': 'Interface real + dominio de politicas, sem endpoint de avaliacao',
    'resultados': evidencias,
}, ensure_ascii=False, indent=2) + '\n')
print('Concluido. A tela nao decide credito; as politicas sao demonstradas pelos testes Java.')
