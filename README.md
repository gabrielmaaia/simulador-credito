# Motor de Crédito — projeto final v1.0.0

Simulação didática de um motor de crédito: o cliente se cadastra, envia uma proposta, o analista avalia e o titular vê a decisão e aceita (ou lê o motivo da recusa). A v1.0.0 fecha o projeto com **fontes simuladas de renda e histórico consultadas em paralelo**, **timeout, retry e circuit breaker por fonte** e **avaliação idempotente**.

Tudo roda em **um único artefato Spring Boot**: interface, API, regras, resiliência e banco H2 no mesmo processo. Nenhum birô, folha de pagamento ou serviço externo é consultado.

## Como o projeto chegou até aqui

As versões 0.4.0 e 0.4.1 não são projetos separados: são etapas do mesmo projeto, preservadas como checkpoints. A entrega final é **uma só**, cumulativa.

| Versão | Data | O que entrou |
|---|---|---|
| v0.1.0 | 09/11 | API de cadastro e consulta, H2 em memória, Swagger |
| v0.3.0 | 17/11 | Tela para usar a API, políticas de crédito, avaliação com decisão e motivos |
| v0.4.0 | 23/11 | Registro/login com JWT, papéis CLIENTE/ANALISTA, área do cliente e aceite |
| v0.4.1 | 23/11 | Regra 18+ nas duas rotas, políticas com fonte legal, arquitetura documentada |
| **v1.0.0** | **23/11** | **Fontes simuladas em paralelo, timeout/retry/circuit breaker, 503 sem gravar, Idempotency-Key** |

Cada etapa partiu do checkpoint anterior; nada foi reescrito. Os diretórios `motor-credito-evolucao-v0.4.0` e `motor-credito-evolucao-v0.4.1` continuam intactos como registro histórico.

## Executar

Com **Java 21 + Maven**, na raiz do projeto:

```bash
mvn spring-boot:run
```

Somente com **Java 21** e o JAR fornecido:

```bash
java -jar motor-credito-final-1.0.0.jar
```

Se aparecer `UnsupportedClassVersionError` ou `class file version 61.0`, o `java` do PATH é antigo (Java 8). Aponte o JDK 21:

```bat
"C:\Program Files\Java\jdk-21\bin\java.exe" -jar motor-credito-final-1.0.0.jar
```

Porta ocupada: acrescente `--server.port=8081`. Abra as telas pela aplicação em execução, nunca pelo arquivo `.html` na pasta (sem servidor, o CSS e a API não funcionam).

| Endereço | Uso |
|---|---|
| http://localhost:8080/ | Console do analista (login obrigatório) |
| http://localhost:8080/cliente.html | Área do cliente (cadastro, login, propostas, aceite) |
| http://localhost:8080/swagger-ui.html | Contrato OpenAPI |
| http://localhost:8080/actuator/health | Health check |

### Conta de demonstração

| E-mail | Senha | Papel |
|---|---|---|
| `analista@motor.local` | `Analista123!` | ANALISTA |

**Somente para demonstração local.** Troque `JWT_SECRET`, `DEMO_OPERATOR_EMAIL` e `DEMO_OPERATOR_PASSWORD` em qualquer ambiente real, ou desligue a conta-semente com `DEMO_OPERATOR_ENABLED=false`. O cadastro público cria apenas CLIENTE.

## Fontes simuladas e resiliência (a etapa final)

A avaliação não lê a renda do corpo da requisição: ela **consulta duas fontes sintéticas** e registra o que cada uma respondeu.

```
POST /propostas/{id}/avaliacoes   (Idempotency-Key obrigatório)
        │
        ├── futuro 1 ─ FonteRendaSimulada ────► executor resiliente ─► circuit breaker "renda"
        └── futuro 2 ─ FonteHistoricoSimulada ► executor resiliente ─► circuit breaker "historico"
                       │
                       ├─ os dois futures são aguardados no mesmo deadline
                       ├─ qualquer falha definitiva → 503, nada é gravado
                       └─ sucesso → política + razões + métricas das fontes → H2
```

| Comportamento | Valor padrão | Como mudar (variável de ambiente) |
|---|---|---|
| Atraso da fonte de renda | 25 ms | `RENDA_SIMULADA_ATRASO_MS` |
| Falhas iniciais da renda | 0 | `RENDA_SIMULADA_FALHAS_INICIAIS` |
| Atraso do histórico | 35 ms | `HISTORICO_SIMULADO_ATRASO_MS` |
| Falhas iniciais do histórico | 0 | `HISTORICO_SIMULADO_FALHAS_INICIAIS` |
| Ocorrências negativas no histórico | 0 | `HISTORICO_SIMULADO_OCORRENCIAS` |
| Tentativas por fonte | 2 | `FONTES_MAX_TENTATIVAS` |
| Timeout por chamada | 700 ms | `FONTES_TIMEOUT_MS` |
| Espera entre tentativas | 40 ms | `FONTES_ESPERA_RETRY_MS` |
| Falhas para abrir o circuito | 2 | `FONTES_LIMITE_FALHAS` |
| Tempo de circuito aberto | 10 s | `FONTES_CIRCUITO_ABERTO_MS` |

**O que as fontes devolvem.** A fonte de renda devolve a renda declarada no cadastro, identificada como `RENDA_SIMULADA`; ela não confirma vínculo, folha ou margem. A fonte de histórico devolve uma contagem de ocorrências configurada no projeto (`HISTORICO_SIMULADO`), não um score de mercado. Se a ocorrência negativa estiver configurada, a proposta é recusada com a razão explícita de que se trata de **regra didática do projeto**, sem alegar critério universal.

**Quando a fonte não se recupera**, a resposta é **503 `FONTE_INDISPONIVEL`**, com detalhe da fonte, tentativas e estado do circuito. Nada é gravado: nem avaliação, nem mudança de status da proposta. O cliente pode tentar de novo.

**Idempotência.** O cabeçalho `Idempotency-Key` é obrigatório (1 a 128 caracteres de `A-Z a-z 0-9 . _ : -`).

| Situação | Resposta |
|---|---|
| Chave nova, fontes ok | **201** com a avaliação criada |
| Mesma chave, mesma proposta | **201** com o **mesmo snapshot** — as fontes não são chamadas de novo |
| Mesma chave, outra proposta | **409** `CHAVE_IDEMPOTENCIA_CONFLITANTE` |
| Chave ausente ou inválida | **400** `CHAVE_IDEMPOTENCIA_OBRIGATORIA` (cabeçalho ausente) ou `CHAVE_IDEMPOTENCIA_INVALIDA` (formato) |

A chave é persistida com restrição única e protegida por travas em stripes dentro do processo. O escopo é **este monólito**: não há coordenação entre réplicas.

## Políticas de crédito e suas fontes

O cálculo é sempre `parcela estimada = valor solicitado ÷ número de parcelas`, **sem juros**. A decisão compara essa parcela com o limite do perfil escolhido pelo cliente.

| Perfil | Limite usado | Origem | Alcance |
|---|---|---|---|
| `CONSIGNADO_CLT` | 35% da remuneração disponível | Art. 30, § 1º, da Portaria MTE nº 435/2025 | Somente crédito consignado no âmbito da CLT |
| `CONSIGNADO_SERVIDOR_FEDERAL` | 35% da parcela do consignado comum | Lei nº 14.509/2022: margem total de até 45%, com 5% para cartão de crédito consignado e 5% para cartão de benefício | Servidores abrangidos pela lei; não soma cartões nem dívidas existentes |
| `CONSERVADORA` | 30% da renda mensal | **Cenário didático** definido em aula | Nenhum alcance normativo |
| `FLEXIVEL` | 40% da renda mensal | **Cenário didático** definido em aula | Nenhum alcance normativo |

Os 30% e 40% **não** são limite do Banco Central, regra de banco ou percentual universal de crédito pessoal. A Lei nº 14.181/2021 exige avaliação responsável do consumidor, mas não fixa percentual único para empréstimo pessoal. A fundamentação completa está em `docs/FUNDAMENTACAO_POLITICAS_E_IDADE.md`.

**Limites da simulação:** não consulta vínculo empregatício, folha, descontos consignados já existentes, margem consumida, cartões, custo efetivo total nem cadastro de crédito. O resultado ilustra um limite de referência; não é concessão de crédito.

## Regra de idade

O motor exige **18 anos completos** para cadastrar proposta. A regra está no servidor (`@Min(18)` nos dois DTOs), nos dois formulários (`min="18"`) e nos testes das duas rotas: idade 17 devolve **400 VALIDACAO**, com a mensagem "A idade mínima para cadastrar proposta neste motor é 18 anos completos", e **nenhuma proposta é persistida**.

Ao explicar a lei, a distinção importa: o Código Civil fixa a maioridade aos 18 anos, mas prevê incapacidade relativa entre 16 e 18 anos e hipóteses de emancipação. Por isso o bloqueio é apresentado como **regra de elegibilidade deste motor**, mais restritiva, e não como afirmação de que todo contrato por menor seja absolutamente proibido.

## Arquitetura: monólito em camadas

Um único artefato (`motor-credito-final-1.0.0.jar`), um processo, um banco em memória. Não há serviços separados, descoberta de serviços, mensageria ou banco externo.

```
Navegador (index.html, cliente.html, app.js, cliente.js)
        │  HTTP + Bearer token
        ▼
Spring Security — filtro JWT (HS256, claim role, 401/403)
        ▼
Controllers — /propostas, /avaliacoes, /cliente/propostas, /auth
        ▼
Services — PropostaService, AvaliacaoService, ClientePropostaService
        │
        ├── OrquestradorFontes ─► executor resiliente ─► circuit breaker (renda | histórico)
        │                                              └─► fontes sintéticas
        ▼
Domínio — PoliticaCredito (4 estratégias), ResultadoPolitica, StatusProposta
        ▼
Repositories (Spring Data JPA) → H2 em memória
```

É um monólito **modular**: as camadas são pacotes Java chamados por método, sem HTTP entre elas e sem deploy separado. As políticas entram por injeção de dependência (`List<PoliticaCredito>`), então um perfil novo não altera controller nem serviço. As fontes são interfaces com implementação simulada — trocar por um cliente HTTP real não muda o serviço de avaliação.

Microsserviços trariam custo operacional (deploy, rede, observabilidade, consistência entre bancos) sem benefício neste tamanho. A resiliência aqui é **dentro do processo**: dois futuros, um deadline, um circuito por fonte.

## Autenticação e papéis

`POST /auth/registrar` (público) cria somente CLIENTE, com senha em BCrypt. `POST /auth/login` devolve `accessToken`, `tokenType`, `expiresIn` (7200 s), `papel` e `nome`. O token é JWT HS256, com `sub` = UUID do usuário e claim `role`. A aplicação é **stateless**: cada chamada leva `Authorization: Bearer <token>`.

| Rota | Acesso |
|---|---|
| `POST /auth/registrar`, `POST /auth/login` | Público |
| `GET/POST /cliente/propostas`, `GET /cliente/propostas/{id}`, `POST /cliente/propostas/{id}/aceite` | CLIENTE |
| `POST /propostas`, `GET /propostas/{id}`, `POST /propostas/{id}/avaliacoes`, `GET /avaliacoes/{id}` | ANALISTA |
| `/swagger-ui.html`, `/v3/api-docs`, `/actuator/health`, arquivos estáticos | Público |

Sem token: **401**. Token válido com papel errado: **403**. Proposta de outro titular: **404**, para não revelar que o registro existe.

## Regras da área do cliente

- O servidor grava o `clienteId` a partir do `sub` do token; o corpo não escolhe o titular.
- Listagem e consulta filtram por titular no banco (`findByIdAndClienteId`).
- A **modalidade é obrigatória** no corpo e fica registrada na proposta.
- **APROVADA** → o titular pode aceitar; o estado vira **ACEITA**. Aceite repetido devolve 200 sem duplicar efeito.
- **RECUSADA** → exibe os motivos; o aceite responde **409** (`PROPOSTA_NAO_APROVADA`).
- **CADASTRADA** → em análise; o aceite também responde 409.
- Proposta ACEITA não pode ser reavaliada: **409** (`PROPOSTA_JA_ACEITA`), preservando o contrato aceito.

## O que a resposta da avaliação mostra

Além da decisão e dos motivos, a resposta traz `chaveIdempotencia`, `tempoProcessamentoMs` e o bloco `fontes`:

```json
{
  "decisao": "APROVADA",
  "politica": "CONSIGNADO_CLT",
  "chaveIdempotencia": "8f0c1c7e-...",
  "tempoProcessamentoMs": 41,
  "fontes": {
    "fonteRenda": "RENDA_SIMULADA",
    "rendaConsiderada": 4000.00,
    "tentativasRenda": 2,
    "tempoRendaMs": 63,
    "rendaRecuperadaAposRetry": true,
    "fonteHistorico": "HISTORICO_SIMULADO",
    "ocorrenciasNegativasHistorico": 0,
    "tentativasHistorico": 1,
    "tempoHistoricoMs": 36,
    "historicoRecuperadoAposRetry": false,
    "tempoParaleloMs": 64
  }
}
```

O console do analista mostra esses números na tela e reutiliza a mesma chave quando a avaliação falha por rede ou recebe 503.

## Testes e validação

```bash
mvn clean verify                       # suíte completa, zero falhas
java -jar target/motor-credito-final-1.0.0.jar
./scripts/validar-jornada.sh           # jornada + idempotência (app já em execução)
./scripts/validar-resiliencia.sh       # sobe o JAR duas vezes: retry e 503
```

A suíte cobre cadastro e consulta, políticas, avaliação, autenticação, área do cliente, regra de idade, interface, retry, timeout, circuit breaker, paralelismo, indisponibilidade sem persistência, replay idempotente e conflito de chave. Os números e as respostas HTTP estão em `docs/VALIDACAO_V1_0_0.md`.

## Persistência e limites

H2 em memória (`jdbc:h2:mem:credito_evolucao`, usuário `sa`, senha vazia). Os dados desaparecem ao parar a aplicação; o checkpoint guarda código e evidências, não o banco.

```sql
SELECT ID, NOME, STATUS, POLITICA, IDADE, CLIENTE_ID FROM PROPOSTAS;
SELECT ID, DECISAO, CHAVE_IDEMPOTENCIA, TENTATIVAS_RENDA, TEMPO_FONTES_MS FROM AVALIACOES;
SELECT ID, EMAIL, PAPEL FROM USUARIOS;
```

Ainda **não** existem: fontes reais (birô, folha, Open Finance), consulta real de margem consignável, juros ou CET, banco persistente, refresh token, recuperação de senha, bloqueio por tentativas, coordenação de idempotência entre réplicas, métricas Prometheus e traces distribuídos.

## Documentação

| Arquivo | Conteúdo |
|---|---|
| `docs/CHECKPOINT_V1_0_0.md` | Estado final, decisões e como retomar o projeto |
| `docs/VALIDACAO_V1_0_0.md` | Testes, validação HTTP e evidências |
| `docs/ROTEIRO_V1_0_0.md` | Roteiro de fala por slide e ordem da demonstração |
| `docs/FUNDAMENTACAO_POLITICAS_E_IDADE.md` | Fontes legais e regra de idade |
| `docs/REGRAS_DIDATICAS.md` | Cálculo sem juros e cenários de ensino |
| `docs/CHECKPOINT_V0_4_0.md`, `docs/CHECKPOINT_V0_4_1.md` | Checkpoints históricos preservados |
