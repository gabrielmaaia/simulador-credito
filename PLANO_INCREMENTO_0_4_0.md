# Plano do incremento v0.4.0 — identidade e jornada do cliente

## Objetivo e limite

Continuar do v0.3.0 preservando cadastro, avaliação, regras Conservadora (30%) e Flexível (40%) e histórico das versões anteriores. Implementar, para apresentação de 24/11, cadastro/login com JWT, autorização de analista e cliente, propostas vinculadas à conta autenticada e a jornada do cliente para acompanhar decisão/razões e aceitar uma proposta aprovada. Não alterar regras didáticas nem apresentar o projeto como produto financeiro de produção. Fontes externas/paralelismo/resiliência planejadas no checkpoint anterior continuam fora deste incremento se não forem explicitamente ampliadas depois.

## API e identidade

Contas terão e-mail único normalizado, hash BCrypt e papéis CLIENTE ou ANALISTA; registro público só cria CLIENTE. Login emite JWT HS256 com subject UUID, papel, `iat` e expiração de duas horas. Secret configurável por `JWT_SECRET`, obrigatório para implantação real; segredo/cadastro de analista de demonstração limitado ao perfil local. Sem sessão de servidor: Authorization Bearer em operações protegidas.

Analistas podem operar os quatro endpoints atuais de cadastro, avaliação e consulta. Clientes podem criar, listar e consultar apenas as propostas que pertencem ao subject do token. Nenhum userId é confiado no body. A consulta cruzada resulta em 404.

## Proposta e aceite

A nova API de cliente cria uma proposta CADASTRADA ligada à conta. A política inicial é definida no servidor como Conservadora; o formulário do cliente não permite selecionar critérios de crédito. A área interna usa a avaliação existente. O cliente vê estado pendente; depois de avaliada, vê decisão e razões. Em RECUSADA, sem botão de aceite. Em APROVADA, pode aceitar; mudança atômica APROVADA→ACEITA, só pelo titular. Repetição em ACEITA devolve estado atual sem duplicar eventos; cadastrada/recusada não é aceita (409). H2 continua em memória.

## Interface

A raiz permanece o console operacional, atrás do login ANALISTA. Página separada `/cliente.html` reúne cadastro, login, envio de proposta, lista, atualização/consulta e ação de aceite. Token só em sessionStorage desta aba; logout o remove. Mesmo tema e componentes de interface atual; avisos de dados sintéticos e H2 volátil.

## Estrutura

`src/main/java/com/fintech/credito/auth/` mantém entidade/enum/repositório, DTOs, serviço JWT/senha e controlador `/auth`. `config/SecurityConfig` converte o papel JWT e separa rotas cliente/analista. `cliente/` contém serviço/DTO/controller do fluxo do titular; `model/Proposta` ganha ownership e estado ACEITA. `src/main/resources/static/` recebe a nova página, script e estilos e login analista no console. `src/test/` cobre autenticação, isolamento entre titulares, regra de aceite e regressão de avaliação. `docs/` guarda resultado e checkpoint.

## Estética e interação

Manter a estética editorial atual do laboratório: fundo azul-cinza muito claro, painéis brancos, texto grafite, realce âmbar e acentos verde/vermelho só para estado. Hierarquia limpa, formulários curtos, feedback explícito, sem assets externos. Área cliente simples e acolhedora, estados APROVADA/RECUSADA/EM ANÁLISE facilmente distinguíveis, explicação legível e sem linguagem de promessa financeira. O aceite é confirmação explícita e produz estado ACEITA visível.
