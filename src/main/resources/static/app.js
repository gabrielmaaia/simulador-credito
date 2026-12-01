'use strict';

const byId = (id) => document.getElementById(id);
const fields = ['nome', 'cpf', 'idade', 'rendaMensal', 'valorSolicitado', 'parcelas', 'politica'];
const money = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const percent = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 4 });
const form = byId('proposta-form');
const queryForm = byId('consulta-form');
let lastProposal = null;
let busy = false;
const POLICY_LABELS = {
  CONSIGNADO_CLT: 'Consignado CLT · 35%',
  CONSIGNADO_SERVIDOR_FEDERAL: 'Servidor federal · 35% da parcela comum',
  CONSERVADORA: 'Didática Conservadora · 30%',
  FLEXIVEL: 'Didática Flexível · 40%',
};
function policyLabel(policy) { return POLICY_LABELS[policy] || String(policy ?? '—'); }
const TOKEN_KEY = 'motorCredito.accessToken';
const SESSION_KEY = 'motorCredito.operatorSession';
const evaluationKeys = new Map();

function newIdempotencyKey() {
  if (globalThis.crypto?.randomUUID) return globalThis.crypto.randomUUID();
  return `aval-${Date.now()}-${Math.random().toString(16).slice(2, 10)}`;
}

/**
 * Uma tentativa lógica de avaliação tem uma chave. Se a resposta não chegar,
 * repetir a chamada reutiliza a mesma chave e o servidor devolve o mesmo snapshot.
 */
function evaluationKeyFor(proposalId) {
  let key = evaluationKeys.get(proposalId);
  if (!key) {
    key = newIdempotencyKey();
    evaluationKeys.set(proposalId, key);
  }
  return key;
}

function operatorToken() { return sessionStorage.getItem(TOKEN_KEY); }
function showOperatorGate(message = '') {
  byId('operator-gate').hidden = false;
  byId('operator-session').hidden = true;
  byId('operator-workspace').hidden = true;
  if (message) feedback('operator-auth-feedback', message, 'error');
}
function showOperatorWorkspace(session) {
  byId('operator-gate').hidden = true;
  byId('operator-session').hidden = false;
  byId('operator-workspace').hidden = false;
  byId('operator-session-name').textContent = ` · ${session.nome || 'Analista'} (ANALISTA)`;
}
function clearOperatorSession(message = '') {
  sessionStorage.removeItem(TOKEN_KEY);
  sessionStorage.removeItem(SESSION_KEY);
  showOperatorGate(message);
}

function feedback(id, text, tone = 'info') {
  const target = byId(id);
  target.textContent = text;
  target.dataset.tone = tone;
  target.hidden = !text;
}

function clearFieldErrors() {
  fields.forEach((name) => {
    byId(`erro-${name}`).textContent = '';
    byId(name).removeAttribute('aria-invalid');
  });
}

function showFieldErrors(details = []) {
  let first = null;
  details.forEach((detail) => {
    const text = String(detail);
    const name = fields.find((field) => text.startsWith(`${field}:`) || text.startsWith(`${field} `));
    if (name) {
      byId(`erro-${name}`).textContent = text.replace(new RegExp(`^${name}:?\\s*`), '');
      byId(name).setAttribute('aria-invalid', 'true');
      first ??= byId(name);
    }
  });
  first?.focus();
}

function setBusy(value) {
  busy = value;
  ['cadastrar-button', 'consultar-button', 'exemplo-button', 'exemplo-conservadora-button',
    'exemplo-flexivel-button', 'consultar-ultimo-button', 'avaliar-button', 'consultar-avaliacao-button']
    .forEach((id) => { byId(id).disabled = value; });
  byId('cadastrar-button').textContent = value ? 'Aguarde…' : 'Cadastrar proposta →';
}

async function apiRequest(path, options = {}) {
  const headers = { Accept: 'application/json', ...(options.headers || {}) };
  const token = operatorToken();
  if (token) headers.Authorization = `Bearer ${token}`;
  const response = await fetch(path, {
    ...options,
    headers,
  });
  const raw = await response.text();
  let body;
  try { body = JSON.parse(raw); }
  catch { body = { mensagem: 'O servidor não retornou JSON. Confirme que a aplicação Java está ativa.' }; }
  if (response.status === 401 && !path.startsWith('/auth/')) clearOperatorSession('Sua sessão expirou. Entre novamente como ANALISTA.');
  return { status: response.status, ok: response.ok, body };
}

function appendDetail(target, label, value) {
  const term = document.createElement('dt');
  const description = document.createElement('dd');
  term.textContent = label;
  description.textContent = String(value ?? '—');
  byId(target).append(term, description);
}

function showRaw(body) {
  byId('resposta-json').textContent = JSON.stringify(body, null, 2);
  byId('json-detalhes').hidden = false;
}

function applyStatus(target, status) {
  const el = byId(target);
  el.textContent = status;
  el.className = `badge status-${String(status).toLowerCase()}`;
}

function renderEvaluation(evaluation) {
  if (!evaluation || typeof evaluation.id !== 'string' || !['APROVADA', 'RECUSADA'].includes(evaluation.decisao)) {
    throw new Error('Resposta de avaliação inválida.');
  }
  byId('avaliacao-resultado').hidden = false;
  applyStatus('avaliacao-decisao', evaluation.decisao);
  byId('avaliacao-id').textContent = evaluation.id;
  byId('avaliacao-detalhes').replaceChildren();
  appendDetail('avaliacao-detalhes', 'Política aplicada', policyLabel(evaluation.politica));
  appendDetail('avaliacao-detalhes', 'Parcela estimada', money.format(evaluation.parcelaEstimada));
  appendDetail('avaliacao-detalhes', 'Comprometimento', percent.format(evaluation.comprometimentoRenda));
  appendDetail('avaliacao-detalhes', 'Limite da política', percent.format(evaluation.limiteComprometimento));
  appendDetail('avaliacao-detalhes', 'Avaliada em', new Date(evaluation.avaliadaEm).toLocaleString('pt-BR'));
  appendDetail('avaliacao-detalhes', 'Tempo total da avaliação', `${evaluation.tempoProcessamentoMs} ms`);
  const fontes = evaluation.fontes;
  if (fontes) {
    const retryRenda = fontes.rendaRecuperadaAposRetry ? ' · recuperada após retry' : '';
    const retryHistorico = fontes.historicoRecuperadoAposRetry ? ' · recuperado após retry' : '';
    appendDetail('avaliacao-detalhes', 'Fonte de renda',
      `${fontes.fonteRenda} · ${fontes.tentativasRenda} tentativa(s) · ${fontes.tempoRendaMs} ms${retryRenda}`);
    appendDetail('avaliacao-detalhes', 'Fonte de histórico',
      `${fontes.fonteHistorico} · ${fontes.ocorrenciasNegativasHistorico} ocorrência(s) · `
      + `${fontes.tentativasHistorico} tentativa(s) · ${fontes.tempoHistoricoMs} ms${retryHistorico}`);
    appendDetail('avaliacao-detalhes', 'Consulta paralela das fontes', `${fontes.tempoParaleloMs} ms`);
  }
  appendDetail('avaliacao-detalhes', 'Chave de idempotência', evaluation.chaveIdempotencia);
  byId('avaliacao-razoes').replaceChildren();
  (evaluation.razoes || []).forEach((reason) => {
    const item = document.createElement('li');
    item.textContent = String(reason);
    byId('avaliacao-razoes').append(item);
  });
  byId('avaliar-button').textContent = 'Criar nova avaliação →';
}

function renderProposal(body, httpStatus) {
  if (!body || typeof body.id !== 'string' || !body.status) throw new Error('Resposta de proposta inválida.');
  lastProposal = body;
  byId('consulta-id').value = body.id;
  byId('resultado-vazio').hidden = true;
  byId('resultado').hidden = false;
  byId('http-status').textContent = `HTTP ${httpStatus}`;
  applyStatus('proposta-status', body.status);
  byId('proposta-id').textContent = body.id;
  byId('proposta-detalhes').replaceChildren();
  const details = [
    ['Nome fictício', body.nome], ['CPF fictício', body.cpf], ['Idade', `${body.idade} anos`],
    ['Renda mensal', money.format(body.rendaMensal)], ['Valor solicitado', money.format(body.valorSolicitado)],
    ['Parcelas', body.parcelas], ['Política registrada', policyLabel(body.politica)],
    ['Criada em', new Date(body.criadaEm).toLocaleString('pt-BR')],
  ];
  details.forEach(([label, value]) => appendDetail('proposta-detalhes', label, value));
  byId('avaliacao-resultado').hidden = true;
  byId('avaliar-button').textContent = 'Avaliar proposta →';
  byId('proposta-dados').open = !body.ultimaAvaliacao;
  feedback('avaliacao-feedback', '');
  if (body.ultimaAvaliacao) {
    renderEvaluation(body.ultimaAvaliacao);
    byId('estado-nota').textContent = 'Decisão, motivos e métricas das fontes recuperados do H2. '
      + 'Repetir a mesma chave devolve este snapshot; “Criar nova avaliação” usa uma chave nova.';
  } else {
    byId('estado-nota').textContent = 'A proposta está cadastrada. Avaliar consulta as fontes simuladas em paralelo, aplica a política salva e grava a decisão.';
  }
  showRaw(body);
}

function hidePreviousResult(message) {
  lastProposal = null;
  byId('resultado').hidden = true;
  byId('resultado-vazio').hidden = false;
  byId('resultado-vazio').textContent = message;
  byId('avaliacao-resultado').hidden = true;
}

function renderError(result, target) {
  const details = Array.isArray(result.body.detalhes) ? result.body.detalhes.map(String) : [];
  const suffix = details.length ? ` ${details.join(' • ')}` : '';
  const message = result.body.mensagem || 'Não foi possível concluir a operação.';
  // Feedback de avaliação fica fora do bloco que pode ser ocultado em um erro.
  const visibleTarget = target === 'avaliacao-feedback' ? 'consulta-feedback' : target;
  feedback(visibleTarget, `HTTP ${result.status} · ${message}${suffix}`, 'error');
  hidePreviousResult(`A última operação retornou HTTP ${result.status}. Veja o JSON para os detalhes. Se reiniciou o H2, cadastre novamente.`);
  showRaw(result.body);
  if (target === 'cadastro-feedback') showFieldErrors(details);
}

function networkError(error, target) {
  hidePreviousResult('Sem resposta confirmada para a última operação. O resultado anterior foi ocultado.');
  byId('json-detalhes').hidden = true;
  const isWrite = target === 'cadastro-feedback' || target === 'avaliacao-feedback';
  let message;
  if (target === 'avaliacao-feedback') {
    message = 'Não foi possível confirmar a avaliação. Clique em Avaliar novamente: a mesma chave de '
      + 'idempotência será reutilizada e o servidor devolverá o mesmo snapshot se ele já tiver sido gravado.';
  } else if (isWrite) {
    message = 'Não foi possível confirmar a operação. A rede pode falhar depois de o servidor salvar. '
      + 'Não reenviamos automaticamente; consulte o registro antes de repetir.';
  } else {
    message = 'Não foi possível acessar a API. Confirme que a aplicação Java está em execução.';
  }
  feedback(target === 'avaliacao-feedback' ? 'consulta-feedback' : target, message, 'error');
}

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  if (busy) return;
  clearFieldErrors();
  if (!byId('nome').value.trim()) byId('nome').setCustomValidity('Informe um nome fictício, sem deixar apenas espaços.');
  if (!form.reportValidity()) return;
  const proposal = {
    nome: byId('nome').value.trim(), cpf: byId('cpf').value.trim(), idade: Number(byId('idade').value),
    rendaMensal: Number(byId('rendaMensal').value), valorSolicitado: Number(byId('valorSolicitado').value),
    parcelas: Number(byId('parcelas').value), politica: byId('politica').value,
  };
  setBusy(true);
  feedback('cadastro-feedback', 'Enviando proposta para a API…');
  try {
    const result = await apiRequest('/propostas', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(proposal),
    });
    if (result.ok && result.status === 201) {
      renderProposal(result.body, result.status);
      feedback('cadastro-feedback', 'HTTP 201 · Proposta cadastrada. Agora clique em Avaliar proposta.', 'success');
      feedback('consulta-feedback', '');
    } else renderError(result, 'cadastro-feedback');
  } catch (error) { networkError(error, 'cadastro-feedback'); }
  finally { setBusy(false); }
});

async function queryProposal() {
  if (busy || !queryForm.reportValidity()) return;
  const id = byId('consulta-id').value.trim();
  if (!id) return;
  setBusy(true);
  feedback('consulta-feedback', 'Consultando proposta e última avaliação…');
  try {
    const result = await apiRequest(`/propostas/${encodeURIComponent(id)}`);
    if (result.ok && result.status === 200) {
      renderProposal(result.body, result.status);
      feedback('consulta-feedback', 'HTTP 200 · Proposta e última avaliação recuperadas do H2.', 'success');
    } else renderError(result, 'consulta-feedback');
  } catch (error) { networkError(error, 'consulta-feedback'); }
  finally { setBusy(false); }
}

byId('avaliar-button').addEventListener('click', async () => {
  if (busy || !lastProposal) return;
  const proposal = lastProposal;
  const chave = evaluationKeyFor(proposal.id);
  setBusy(true);
  feedback('avaliacao-feedback', 'Consultando renda e histórico simulados em paralelo…');
  try {
    const result = await apiRequest(`/propostas/${encodeURIComponent(proposal.id)}/avaliacoes`, {
      method: 'POST', headers: { 'Idempotency-Key': chave },
    });
    if (result.ok && result.status === 201) {
      evaluationKeys.delete(proposal.id);
      renderProposal({ ...proposal, status: result.body.decisao, ultimaAvaliacao: result.body }, result.status);
      showRaw(result.body);
      const fontes = result.body.fontes;
      const detalhe = fontes
        ? ` Fontes em ${fontes.tempoParaleloMs} ms (renda: ${fontes.tentativasRenda} tentativa(s), `
          + `histórico: ${fontes.tentativasHistorico} tentativa(s)).`
        : '';
      feedback('avaliacao-feedback',
        `HTTP 201 · ${result.body.decisao}. Decisão, motivos e métricas salvos no H2.${detalhe}`, 'success');
      feedback('cadastro-feedback', 'Proposta cadastrada e avaliada pela API.', 'success');
    } else if (result.status === 503) {
      // A fonte simulada não respondeu: nada foi gravado e a proposta segue CADASTRADA.
      // Mantemos a proposta e a mesma chave para que a próxima tentativa seja idempotente.
      byId('avaliacao-resultado').hidden = true;
      showRaw(result.body);
      feedback('avaliacao-feedback',
        `HTTP 503 · ${result.body.mensagem || 'Fonte simulada indisponível.'} `
        + 'Nada foi gravado. Clique em Avaliar novamente: a mesma chave será reutilizada.', 'error');
    } else renderError(result, 'avaliacao-feedback');
  } catch (error) { networkError(error, 'avaliacao-feedback'); }
  finally { setBusy(false); }
});

byId('consultar-avaliacao-button').addEventListener('click', async () => {
  if (busy || !lastProposal?.ultimaAvaliacao) return;
  const proposal = lastProposal;
  const id = proposal.ultimaAvaliacao.id;
  setBusy(true);
  feedback('avaliacao-feedback', 'Consultando a avaliação salva…');
  try {
    const result = await apiRequest(`/avaliacoes/${encodeURIComponent(id)}`);
    if (result.ok && result.status === 200) {
      renderProposal({ ...proposal, ultimaAvaliacao: result.body }, result.status);
      showRaw(result.body);
      feedback('avaliacao-feedback', 'HTTP 200 · Esta decisão foi recuperada do H2, não recalculada.', 'success');
    } else renderError(result, 'avaliacao-feedback');
  } catch (error) { networkError(error, 'avaliacao-feedback'); }
  finally { setBusy(false); }
});

byId('nome').addEventListener('input', () => byId('nome').setCustomValidity(''));
fields.forEach((name) => byId(name).addEventListener('input', () => {
  byId(name).removeAttribute('aria-invalid');
  byId(`erro-${name}`).textContent = '';
}));
queryForm.addEventListener('submit', (event) => { event.preventDefault(); queryProposal(); });
byId('consultar-ultimo-button').addEventListener('click', () => {
  if (lastProposal) { byId('consulta-id').value = lastProposal.id; queryProposal(); }
});

function fillExample(policy, comparison = false) {
  if (busy) return;
  const example = { nome: comparison ? 'Pessoa Sintética · Caso 35%' : 'Pessoa Sintética da Demonstração',
    cpf: '00000000000', idade: 30, rendaMensal: comparison ? '1000.00' : '5000.00',
    valorSolicitado: comparison ? '1050.00' : '12000.00', parcelas: comparison ? 3 : 12, politica: policy };
  Object.entries(example).forEach(([name, value]) => { byId(name).value = String(value); });
  byId('nome').setCustomValidity('');
  clearFieldErrors();
  hidePreviousResult('Novo exemplo preenchido. Cadastre a proposta para depois avaliá-la.');
  byId('json-detalhes').hidden = true;
  feedback('consulta-feedback', '');
  feedback('cadastro-feedback', 'Exemplo sintético preenchido. Clique em Cadastrar proposta; depois, em Avaliar.');
  byId('nome').focus();
}
byId('exemplo-button').addEventListener('click', () => fillExample('CONSIGNADO_CLT'));
byId('exemplo-conservadora-button').addEventListener('click', () => fillExample('CONSERVADORA', true));
byId('exemplo-flexivel-button').addEventListener('click', () => fillExample('FLEXIVEL', true));
byId('copiar-button').addEventListener('click', async () => {
  if (!lastProposal) return;
  try {
    await navigator.clipboard.writeText(lastProposal.id);
    feedback('consulta-feedback', 'UUID copiado para a área de transferência.', 'success');
  } catch {
    byId('consulta-id').value = lastProposal.id;
    byId('consulta-id').focus();
    byId('consulta-id').select();
    feedback('consulta-feedback', 'UUID selecionado no campo de consulta. Use Ctrl+C ou Command+C.');
  }
});

byId('operator-login-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const button = event.currentTarget.querySelector('button[type="submit"]');
  button.disabled = true;
  feedback('operator-auth-feedback', 'Autenticando…');
  try {
    const result = await apiRequest('/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: byId('operator-email').value.trim(), senha: byId('operator-password').value }) });
    if (result.ok && result.body.papel === 'ANALISTA' && result.body.accessToken) {
      const session = { nome: result.body.nome, papel: result.body.papel };
      sessionStorage.setItem(TOKEN_KEY, result.body.accessToken);
      sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
      feedback('operator-auth-feedback', 'Login concluído.', 'success');
      showOperatorWorkspace(session);
    } else if (result.status === 403) feedback('operator-auth-feedback', 'Acesso negado: esta conta não é ANALISTA.', 'error');
    else feedback('operator-auth-feedback', `HTTP ${result.status} · ${result.body.mensagem || 'E-mail ou senha inválidos.'}`, 'error');
  } catch { feedback('operator-auth-feedback', 'Não foi possível acessar a API. Confirme que a aplicação Java está ativa.', 'error'); }
  finally { button.disabled = false; }
});
byId('operator-logout').addEventListener('click', () => clearOperatorSession('Sessão encerrada.'));
try {
  const saved = JSON.parse(sessionStorage.getItem(SESSION_KEY) || 'null');
  if (operatorToken() && saved?.papel === 'ANALISTA') showOperatorWorkspace(saved);
  else showOperatorGate();
} catch { clearOperatorSession(); }
