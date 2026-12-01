# Incremento v0.3.0 — avaliação integrada, 17/11/2026

## Escopo solicitado

Continuar da v0.2.0. Agora integrar as políticas existentes à API, persistir decisão/razões e exibir o resultado na tela. Atualizar a apresentação no modelo aprovado e descrevê-la como tela para usar os endpoints, sem citar suas tecnologias.

A v0.2.0 foi preservada em pasta e ZIP separados. As regras não mudam: Conservadora até 30% e Flexível até 40% da renda, parcela estimada sem juros, limite exato aceito. Reutilizar as classes Java existentes.

Não implementar fontes externas/simuladas, paralelismo, timeout, retry, Circuit Breaker, idempotência, Kafka ou login. Esse último bloco continua para a próxima semana. Não reutilizar o MVP amplo anterior.

## Contratos compartilhados

`POST /propostas` continua 201 e cria CADASTRADA. `GET /propostas/{id}` continua 200 com os dados da proposta; passa a incluir `ultimaAvaliacao` (null quando não avaliada). Depois de avaliar, `status` passa a APROVADA ou RECUSADA.

`POST /propostas/{id}/avaliacoes` **sem body obrigatório** usa a política armazenada na proposta, chama o Strategy e salva uma nova avaliação. Retorna 201, Location `/avaliacoes/{id}` e `AvaliacaoResponse`.

`GET /avaliacoes/{id}` retorna 200 com o resultado salvo. Proposta/avaliação inexistente retorna 404 no formato ApiError existente; UUID malformado 400. `/propostas/{id}/aval` continua inexistente.

`AvaliacaoResponse` será record:

- UUID id;
- UUID propostaId;
- TipoPolitica politica;
- StatusDecisao decisao (APROVADA ou RECUSADA);
- BigDecimal parcelaEstimada;
- BigDecimal comprometimentoRenda (fração, ex. 0.35);
- BigDecimal limiteComprometimento (fração, ex. 0.30);
- List<String> razoes;
- Instant avaliadaEm (precisão microsegundos);
- long tempoProcessamentoMs (medição não negativa da aplicação, não benchmark).

`PropostaResponse` conserva os campos anteriores e adiciona `AvaliacaoResponse ultimaAvaliacao` no final. `StatusProposta`: CADASTRADA, APROVADA, RECUSADA. A entidade Proposta registra `UUID ultimaAvaliacaoId` e um método para atualizar status/última avaliação. A avaliação é um snapshot imutável dos números e das razões produzidas pela política.

Persistir avaliação e atualização da proposta na mesma transação. JPA Avaliacao possui proposalId e campos do resultado, e razões em ElementCollection ordenada. Não serializar entidades diretamente. Cadastro sem avaliação continua compatível com os testes anteriores.

Cada POST de avaliação cria novo registro; repetir não tem garantia de idempotência nesta etapa. A interface bloqueia cliques concorrentes enquanto aguarda, sem reenvio automático. H2 continua em memória e perde registros ao reiniciar.

## Tela e demonstração

Adicionar botão Avaliar proposta à resposta do cadastro/consulta. Ele envia POST à rota nova; mostra APROVADA/RECUSADA, política aplicada, parcela, comprometimento, limite, motivos e UUID da avaliação. O GET da proposta repopula a última decisão salva; GET da avaliação permite confirmar o snapshot salvo.

Adicionar atalhos de exemplo: Conservadora com caso de 35% e Flexível com o mesmo caso. Cadastro de cada proposta registra a política; avaliar usa essa política, não o seletor atual do formulário. Manter exemplos fictícios e feedback dos erros reais.

## Responsabilidades

Backend: model/Proposta e StatusProposta; nova Avaliacao; DTO AvaliacaoResponse e PropostaResponse; repos; services; controllers de avaliação e proposta; configuração do Strategy. Principal: handler de exceção, versão/OpenAPI, interface, script HTTP, evidências, empacotamento e slides. Testes: agente dedicado para integração da avaliação e ajuste do contrato OpenAPI anterior. Nenhum código novo de resiliência.
