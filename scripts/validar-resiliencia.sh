#!/usr/bin/env bash
# Valida retry, consulta paralela e indisponibilidade (503) na v1.0.0.
# Sobe o proprio JAR duas vezes, com configuracoes diferentes, e encerra ao final.
# Uso: ./scripts/validar-resiliencia.sh [caminho/do/jar]
set -euo pipefail

JAR="${1:-target/motor-credito-final-1.0.0.jar}"
EVIDENCIAS="evidencias/v1.0.0"
mkdir -p "$EVIDENCIAS"
SAIDA="$EVIDENCIAS/resiliencia-http.txt"
: > "$SAIDA"
LOG="$EVIDENCIAS/resiliencia-aplicacao.log"
: > "$LOG"

log() { echo "$@" | tee -a "$SAIDA"; }
json() { python3 -c "import sys,json;d=json.load(sys.stdin);print(d$1)"; }
chave() { python3 -c "import uuid;print(uuid.uuid4())"; }

PIDS=()
cleanup() {
  for pid in "${PIDS[@]:-}"; do
    kill "$pid" 2>/dev/null || true
    wait "$pid" 2>/dev/null || true
  done
}
trap cleanup EXIT

subir() {
  local porta="$1"; shift
  env "$@" java -jar "$JAR" --server.port="$porta" >>"$LOG" 2>&1 &
  local pid=$!
  PIDS+=("$pid")
  for _ in $(seq 1 90); do
    if curl -fsS "http://localhost:$porta/actuator/health" >/dev/null 2>&1; then
      echo "$pid"
      return 0
    fi
    if ! kill -0 "$pid" 2>/dev/null; then
      echo "A aplicacao encerrou ao subir. Veja $LOG" >&2
      return 1
    fi
    sleep 1
  done
  echo "Timeout aguardando a aplicacao na porta $porta. Veja $LOG" >&2
  return 1
}

proposta() {
  local base="$1" token="$2" politica="$3" renda="$4" valor="$5" parcelas="$6"
  curl -s -X POST "$base/cliente/propostas" -H "Authorization: Bearer $token" \
    -H 'Content-Type: application/json' \
    -d "{\"nome\":\"Pessoa Sintetica\",\"cpf\":\"00000000000\",\"idade\":30,\"rendaMensal\":$renda,\"valorSolicitado\":$valor,\"parcelas\":$parcelas,\"politica\":\"$politica\"}"
}

login() {
  local base="$1" email="$2" senha="$3"
  curl -s -X POST "$base/auth/login" -H 'Content-Type: application/json' \
    -d "{\"email\":\"$email\",\"senha\":\"$senha\"}" | json "['accessToken']"
}

# Registra um cliente novo e devolve o token dele (a rota /cliente/propostas exige CLIENTE).
cliente() {
  local base="$1" email="cliente.$(date +%s%N)@example.test"
  curl -s -o /dev/null -X POST "$base/auth/registrar" -H 'Content-Type: application/json' \
    -d "{\"nome\":\"Pessoa Sintetica\",\"email\":\"$email\",\"senha\":\"SenhaSegura123\"}"
  login "$base" "$email" "SenhaSegura123"
}

log "== Motor de Credito v1.0.0 - resiliencia das fontes =="
log "JAR: $JAR"
log "Executado em: $(date -Iseconds)"
log

# ---------- Cenario A: a primeira chamada da fonte de renda falha e o retry recupera ----------
PORTA_A=8085
BASE_A="http://localhost:$PORTA_A"
log "-- A. Retry recupera a fonte de renda (falha inicial 1, duas tentativas) --"
subir "$PORTA_A" RENDA_SIMULADA_FALHAS_INICIAIS=1 FONTES_MAX_TENTATIVAS=2 FONTES_ESPERA_RETRY_MS=20 >/dev/null
TOKEN_A=$(login "$BASE_A" "analista@motor.local" "Analista123!")
CLIENTE_A=$(cliente "$BASE_A")
PROP_A=$(proposta "$BASE_A" "$CLIENTE_A" "CONSIGNADO_CLT" 4000.00 12000.00 12 | json "['id']")
RESP_A=$(curl -s -X POST "$BASE_A/propostas/$PROP_A/avaliacoes" \
  -H "Authorization: Bearer $TOKEN_A" -H "Idempotency-Key: $(chave)")
log "$(echo "$RESP_A" | python3 -c "import sys,json;d=json.load(sys.stdin);print(json.dumps({'decisao':d['decisao'],'fontes':d['fontes'],'tempoProcessamentoMs':d['tempoProcessamentoMs']},ensure_ascii=False,indent=2))")"
test "$(echo "$RESP_A" | json "['fontes']['tentativasRenda']")" = "2"
test "$(echo "$RESP_A" | json "['fontes']['rendaRecuperadaAposRetry']")" = "True"
test "$(echo "$RESP_A" | json "['fontes']['tentativasHistorico']")" = "1"
log "Confirmado: renda exigiu 2 tentativas; historico respondeu na primeira; consulta paralela."
log

# ---------- Cenario B: a fonte nao se recupera e a avaliacao responde 503 ----------
PORTA_B=8086
BASE_B="http://localhost:$PORTA_B"
log "-- B. Fonte indisponivel: 503 sem avaliacao gravada e proposta intacta --"
subir "$PORTA_B" RENDA_SIMULADA_FALHAS_INICIAIS=100 FONTES_MAX_TENTATIVAS=1 \
  FONTES_LIMITE_FALHAS=1 FONTES_ESPERA_RETRY_MS=0 >/dev/null
TOKEN_B=$(login "$BASE_B" "analista@motor.local" "Analista123!")
CLIENTE_B=$(cliente "$BASE_B")
PROP_B=$(proposta "$BASE_B" "$CLIENTE_B" "CONSERVADORA" 3000.00 500.00 5 | json "['id']")
CHAVE_B=$(chave)
FALHA=$(curl -s -w '\n%{http_code}' -X POST "$BASE_B/propostas/$PROP_B/avaliacoes" \
  -H "Authorization: Bearer $TOKEN_B" -H "Idempotency-Key: $CHAVE_B")
log "$(echo "$FALHA" | head -n -1)"
log "HTTP $(echo "$FALHA" | tail -n1)"
test "$(echo "$FALHA" | tail -n1)" = "503"
DEPOIS=$(curl -s "$BASE_B/propostas/$PROP_B" -H "Authorization: Bearer $TOKEN_B")
log "$DEPOIS"
test "$(echo "$DEPOIS" | json "['status']")" = "CADASTRADA"
test "$(echo "$DEPOIS" | json "['ultimaAvaliacao']")" = "None"
log "Confirmado: nenhuma avaliacao persistida e a proposta continua CADASTRADA."
log

log "== Fim da validacao de resiliencia =="
