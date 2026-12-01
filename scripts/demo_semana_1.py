#!/usr/bin/env python3
"""Demonstra exclusivamente cadastro e consulta; nao avalia credito."""
import argparse,json,uuid
from pathlib import Path
from urllib.request import Request,urlopen
from urllib.error import HTTPError

parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--base-url',default='http://localhost:8080')
args=parser.parse_args();base=args.base_url.rstrip('/')
root=Path(__file__).resolve().parents[1];evidencias=[]

def chamar(nome,metodo,caminho,payload=None,esperado=200):
    data=None if payload is None else json.dumps(payload).encode()
    request=Request(base+caminho,data=data,method=metodo,headers={'Content-Type':'application/json'})
    try:
        response=urlopen(request,timeout=15)
    except HTTPError as error:
        response=error
    with response:
        code=response.status;raw=response.read().decode();headers=dict(response.headers.items())
    try:body=json.loads(raw)
    except json.JSONDecodeError:body=raw
    assert code==esperado,f'{nome}: HTTP {code}, esperado {esperado}; {body}'
    evidencias.append({'cenario':nome,'metodo':metodo,'caminho':caminho,'http':code,'resposta':body})
    print(f'{nome}: HTTP {code}')
    return body,headers

health,_=chamar('Aplicacao iniciada','GET','/actuator/health');assert health['status']=='UP'
entrada=json.loads((root/'examples/proposta-valida.json').read_text())
proposta,headers=chamar('Cadastro real no H2','POST','/propostas',entrada,201)
assert proposta['status']=='CADASTRADA';uuid.UUID(proposta['id'])
assert headers.get('Location',headers.get('location'))=='/propostas/'+proposta['id']
consulta,_=chamar('Consulta pelo UUID','GET','/propostas/'+proposta['id'])
assert consulta==proposta
invalida=json.loads((root/'examples/proposta-invalida.json').read_text())
erro,_=chamar('Rejeitar entrada invalida','POST','/propostas',invalida,400)
assert erro['codigo']=='VALIDACAO' and len(erro['detalhes'])>=3
chamar('Proposta inexistente','GET','/propostas/'+str(uuid.uuid4()),esperado=404)
chamar('Identificador invalido','GET','/propostas/abc',esperado=400)
spec,_=chamar('OpenAPI desta etapa','GET','/v3/api-docs')
assert set(spec['paths'])=={'/propostas','/propostas/{id}'}
assert '201' in spec['paths']['/propostas']['post']['responses']
chamar('Avaliacao ainda nao implementada','POST','/propostas/'+proposta['id']+'/aval',esperado=404)
# Swagger e SQL possuem evidencias separadas, verificadas no ambiente de demonstracao.
(root/'docs').mkdir(exist_ok=True)
(root/'docs/resultados-http-semana-1.json').write_text(json.dumps({'versao':'0.1.0','etapa':'Semana 1: somente cadastro e consulta','resultados':evidencias},ensure_ascii=False,indent=2)+'\n')
print('Demonstracao concluida. Nenhuma aprovacao, recusa, fonte paralela ou resiliencia nesta etapa.')
