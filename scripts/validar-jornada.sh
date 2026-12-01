#!/usr/bin/env bash
# Valida a jornada completa da v1.0.0 contra uma instância local já em execução.
# Uso: ./scripts/validar-jornada.sh [http://localhost:8080]
set -euo pipefail

BASE="${1:-http://localhost:8080}"
EVIDENCIAS="evidencias/v1.0.0"
mkdir -p "$EVIDENCIAS"
SAIDA="$EVIDENCIAS/jornada-http.txt"
: > "$SAIDA"

log() { echo "$@" | tee -a "$SAIDA"; }
json() { python3 -c "import sys,json;d=json.load(sys.stdin);print(d$1)"; }
chave() { python3 -c "import uuid;print(uuid.uuid4())"; }

log "== Motor de Credito v1.0.0 - validacao HTTP =="
log "Base: $BASE"
log "Executado em: $(date -Iseconds)"
log

EMAIL="cliente.demo.$(date +%s)@example.test"
SENHA="SenhaSegura123"

log "-- 1. Registro publico de cliente --"
REG=$(curl -s -w '\n%{http_code}' -X POST "$BASE/auth/registrar" -H 'Content-Type: application/json' \
  -d "{\"nome\":\"Cliente Demonstracao\",\"email\":\"  ${EMAIL^^}  \",\"senha\":\"$SENHA\"}")
log "$(echo "$REG" | head -n -1)"
log "HTTP $(echo "$REG" | tail -n1)"
log

log "-- 2. Login do cliente (JWT) --"
LOGIN=$(curl -s -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"senha\":\"$SENHA\"}")
log "$(echo "$LOGIN" | python3 -c "import sys,json;d=json.load(sys.stdin);print(json.dumps({k:(v[:24]+'...' if k=='accessToken' else v) for k,v in d.items()},ensure_ascii=False,indent=2))")"
TOKEN_CLIENTE=$(echo "$LOGIN" | json "['accessToken']")
log

log "-- 3. Cliente cria proposta (modalidade obrigatoria) --"
PROP=$(curl -s -w '\n%{http_code}' -X POST "$BASE/cliente/propostas" \
  -H "Authorization: Bearer $TOKEN_CLIENTE" -H 'Content-Type: application/json' \
  -d '{"nome":"Cliente Demonstracao","cpf":"00000000000","idade":30,"rendaMensal":4000.00,"valorSolicitado":12000.00,"parcelas":12,"politica":"CONSIGNADO_CLT"}')
log "$(echo "$PROP" | head -n -1)"
log "HTTP $(echo "$PROP" | tail -n1)"
ID=$(echo "$PROP" | head -n -1 | json "['id']")
log "Proposta: $ID"
log

log "-- 4. Sem token a area do cliente responde 401 --"
curl -s -o /dev/null -w 'HTTP %{http_code}\n' "$BASE/cliente/propostas" | tee -a "$SAIDA"
log

log "-- 5. Login do analista de demonstracao --"
TOKEN_ANALISTA=$(curl -s -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"analista@motor.local","senha":"Analista123!"}' | json "['accessToken']")
log "Token de analista obtido: ${TOKEN_ANALISTA:0:24}..."
log

log "-- 6. Cliente nao acessa o console operacional (403) --"
curl -s -o /dev/null -w 'HTTP %{http_code}\n' -H "Authorization: Bearer $TOKEN_CLIENTE" \
  "$BASE/propostas/$ID" | tee -a "$SAIDA"
log

log "-- 7. Analista avalia com Idempotency-Key --"
CHAVE=$(chave)
AVAL=$(curl -s -w '\n%{http_code}' -X POST "$BASE/propostas/$ID/avaliacoes" \
  -H "Authorization: Bearer $TOKEN_ANALISTA" -H "Idempotency-Key: $CHAVE")
log "$(echo "$AVAL" | head -n -1)"
log "HTTP $(echo "$AVAL" | tail -n1)"
AVAL_ID=$(echo "$AVAL" | head -n -1 | json "['id']")
log "Chave: $CHAVE"
log "Avaliacao: $AVAL_ID"
log

log "-- 8. Replay da mesma chave devolve o mesmo snapshot (201, mesmo id) --"
REPLAY=$(curl -s -w '\n%{http_code}' -X POST "$BASE/propostas/$ID/avaliacoes" \
  -H "Authorization: Bearer $TOKEN_ANALISTA" -H "Idempotency-Key: $CHAVE")
log "HTTP $(echo "$REPLAY" | tail -n1) · id $(echo "$REPLAY" | head -n -1 | json "['id']")"
test "$(echo "$REPLAY" | head -n -1 | json "['id']")" = "$AVAL_ID"
log "Mesmo id confirmado: nenhuma avaliacao nova foi criada."
log

log "-- 9. Mesma chave em outra proposta responde 409 --"
OUTRA=$(curl -s -X POST "$BASE/cliente/propostas" -H "Authorization: Bearer $TOKEN_CLIENTE" \
  -H 'Content-Type: application/json' \
  -d '{"nome":"Cliente Demonstracao","cpf":"00000000000","idade":30,"rendaMensal":4000.00,"valorSolicitado":6000.00,"parcelas":12,"politica":"CONSIGNADO_CLT"}' | json "['id']")
curl -s -w '\nHTTP %{http_code}\n' -X POST "$BASE/propostas/$OUTRA/avaliacoes" \
  -H "Authorization: Bearer $TOKEN_ANALISTA" -H "Idempotency-Key: $CHAVE" | tee -a "$SAIDA"
log

log "-- 10. Sem Idempotency-Key a avaliacao e recusada (400) --"
curl -s -w '\nHTTP %{http_code}\n' -X POST "$BASE/propostas/$OUTRA/avaliacoes" \
  -H "Authorization: Bearer $TOKEN_ANALISTA" | tee -a "$SAIDA"
log

log "-- 11. Cliente consulta a propria proposta aprovada --"
curl -s "$BASE/cliente/propostas/$ID" -H "Authorization: Bearer $TOKEN_CLIENTE" | tee -a "$SAIDA"
log

log "-- 12. Cliente aceita a proposta aprovada --"
ACEITE=$(curl -s -w '\n%{http_code}' -X POST "$BASE/cliente/propostas/$ID/aceite" -H "Authorization: Bearer $TOKEN_CLIENTE")
log "$(echo "$ACEITE" | head -n -1)"
log "HTTP $(echo "$ACEITE" | tail -n1)"
log

log "-- 13. Proposta aceita nao pode ser reavaliada (409) --"
curl -s -w '\nHTTP %{http_code}\n' -X POST "$BASE/propostas/$ID/avaliacoes" \
  -H "Authorization: Bearer $TOKEN_ANALISTA" -H "Idempotency-Key: $(chave)" | tee -a "$SAIDA"
log

log "-- 14. Caso de recusa: parcela de 40% da renda na politica didatica de 30% --"
REC=$(curl -s -X POST "$BASE/cliente/propostas" -H "Authorization: Bearer $TOKEN_CLIENTE" \
  -H 'Content-Type: application/json' \
  -d '{"nome":"Cliente Demonstracao","cpf":"00000000000","idade":30,"rendaMensal":1000.00,"valorSolicitado":400.00,"parcelas":1,"politica":"CONSERVADORA"}' | json "['id']")
curl -s -o /dev/null -X POST "$BASE/propostas/$REC/avaliacoes" \
  -H "Authorization: Bearer $TOKEN_ANALISTA" -H "Idempotency-Key: $(chave)"
log "$(curl -s "$BASE/cliente/propostas/$REC" -H "Authorization: Bearer $TOKEN_CLIENTE")"
log

log "-- 15. Recusada nao aceita: 409 com motivo --"
curl -s -w '\nHTTP %{http_code}\n' -X POST "$BASE/cliente/propostas/$REC/aceite" \
  -H "Authorization: Bearer $TOKEN_CLIENTE" | tee -a "$SAIDA"
log

log "-- 16. Isolamento: segunda conta nao ve a proposta da primeira (404) --"
EMAIL2="cliente.isolado.$(date +%s)@example.test"
curl -s -o /dev/null -X POST "$BASE/auth/registrar" -H 'Content-Type: application/json' \
  -d "{\"nome\":\"Cliente Isolado\",\"email\":\"$EMAIL2\",\"senha\":\"$SENHA\"}"
TOKEN2=$(curl -s -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL2\",\"senha\":\"$SENHA\"}" | json "['accessToken']")
curl -s -o /dev/null -w 'GET proposta alheia: HTTP %{http_code}\n' \
  -H "Authorization: Bearer $TOKEN2" "$BASE/cliente/propostas/$ID" | tee -a "$SAIDA"
curl -s -H "Authorization: Bearer $TOKEN2" "$BASE/cliente/propostas" | tee -a "$SAIDA"
log

log "-- 17. Idade 17 bloqueada nas duas rotas, sem persistir --"
curl -s -w '\nHTTP %{http_code}\n' -X POST "$BASE/cliente/propostas" -H "Authorization: Bearer $TOKEN_CLIENTE" \
  -H 'Content-Type: application/json' \
  -d '{"nome":"Cliente Menor","cpf":"00000000000","idade":17,"rendaMensal":3000.00,"valorSolicitado":6000.00,"parcelas":12,"politica":"CONSIGNADO_CLT"}' | tee -a "$SAIDA"
curl -s -o /dev/null -w 'POST /propostas (analista) com idade 17: HTTP %{http_code}\n' \
  -X POST "$BASE/propostas" -H "Authorization: Bearer $TOKEN_ANALISTA" -H 'Content-Type: application/json' \
  -d '{"nome":"Cliente Menor","cpf":"00000000000","idade":17,"rendaMensal":3000.00,"valorSolicitado":6000.00,"parcelas":12,"politica":"CONSIGNADO_CLT"}' | tee -a "$SAIDA"
log

log "== Fim da validacao =="
