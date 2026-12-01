# Incremento v0.2.0 — evolução acumulada até 17/11/2026

## Base e escopo aprovado

A raiz de trabalho é `motor-credito-evolucao`, copiada da versão v0.1.0. A pasta `motor-credito-semana-1` e seu ZIP de checkpoint permanecem preservados. Não reutilizar a implementação ampla `motor-credito`.

A base concluída em 09/11/2026 continha cadastro e consulta pela API, DTOs, H2, Swagger e 15 testes. A apresentação prevista para 10/11 não ocorreu. A interface era uma ideia discutida, mas não havia sido implementada; será entregue agora. Não atribuir trabalho a dias em que ele não aconteceu.

Este incremento entrega uma página HTML de cadastro e consulta, servida pelo próprio Spring Boot, com CSS e JavaScript locais e chamadas reais aos endpoints existentes. Não há frontend Node, banco gerenciado ou publicação de site separado. O produto continua sendo um projeto Java executável localmente, entregue em ZIP e JAR.

No domínio Java serão implementadas `PoliticaCredito`, `PoliticaConservadora`, `PoliticaFlexivel` e um resultado explicável. Regras confirmadas pelo usuário em 17/11/2026: parcela estimada = valor solicitado / parcelas, sem juros. Conservadora aceita até 30% da renda mensal; Flexível até 40%. O limite exato é aceito; acima do limite recusa. Usar BigDecimal e comparação exata por multiplicação para evitar erros de arredondamento na fronteira.

**As políticas serão testadas, mas não integradas aos endpoints neste incremento.** A API e a tela continuam retornando somente CADASTRADA. Não criar endpoints de avaliação nem simular resultados de aprovação na interface. Não implementar fontes externas, paralelismo, timeout, retry, Circuit Breaker, idempotência ou Kafka.

## Estrutura

- `src/main/java/com/fintech/credito/`: camadas atuais preservadas.
- `domain/`: políticas puras e resultado da política, sem dependência de controller, JPA ou integrações.
- `src/main/resources/static/`: `index.html`, `styles.css`, `app.js` e ícone local; formulário e consulta por UUID.
- `src/test/java/`: regressão dos 15 testes e novos testes de domínio e contrato da página.
- `examples/` e `scripts/`: entradas sintéticas e demonstração reproduzível.
- `docs/`: evidências, roteiro acumulado, regras aprovadas e novo checkpoint.

## Design

Usar como referência o modelo visual aprovado da apresentação: fundo claro, grafite para títulos, laranja como destaque e verde para sucesso. Estética de ferramenta técnica editorial; página limpa, sem fotografias decorativas. Cabeçalho compacto com identidade do motor e versão, formulário amplo à esquerda e consulta/retorno à direita. Em telas pequenas, empilhar as áreas. Tipografia de sistema local para funcionar sem internet.

O título principal é “Da proposta ao registro, em uma tela”. Explicar que se trata de dados fictícios e que CADASTRADA não significa APROVADO. Botões: “Cadastrar proposta”, “Consultar proposta”, “Preencher exemplo” e “Copiar UUID”. Avisos inline, foco visível, labels explícitos, feedback aria-live e bloqueio de envios repetidos durante carregamento. Texto retornado pela API inserido por textContent, nunca HTML executável.

Não usar números ou indicadores falsos. Mostrar os códigos HTTP realmente recebidos e a resposta real, além de campos formatados. Explicar as políticas como “implementadas e testadas no Java, integração futura”, sem disponibilizar um botão de decisão.

## Apresentação

Atualizar a apresentação existente no modelo claro/laranja aprovado. Uma apresentação cumulativa do período 09–17/11, com um slide-resumo das duas etapas e o restante explicando interface, políticas, evidências e próximo passo. Não dizer que as novidades já existiam em 10/11.
