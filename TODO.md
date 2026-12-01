# Projeto final v1.0.0 — encerramento

- [x] Consolidar 0.4.0 e 0.4.1 como etapas do mesmo projeto final, preservando os checkpoints.
- [x] Implementar fontes sintéticas de renda e histórico consultadas em paralelo.
- [x] Aplicar timeout por chamada, retry limitado e circuit breaker independente por fonte.
- [x] Responder 503 quando uma fonte não se recupera, sem persistir avaliação nem alterar a proposta.
- [x] Exigir Idempotency-Key: replay devolve o mesmo snapshot; chave em outra proposta responde 409.
- [x] Persistir e exibir métricas das fontes, tempo total e chave de idempotência.
- [x] Configurar ocorrência negativa no histórico sintético como regra didática explícita.
- [x] Atualizar console do analista, textos e versão exibida para 1.0.0.
- [x] Reescrever scripts de validação da jornada e da resiliência.
- [x] Atualizar README, checkpoint, validação e roteiro de fala por slide.
- [x] Atualizar a apresentação: evolução consolidada, fontes/resiliência e encerramento sem próximos passos.
- [x] Validar suíte, JAR por HTTP e empacotar a entrega final.

## Evidências

- `mvn clean verify`: 100 testes, zero falhas e zero erros.
- `scripts/validar-jornada.sh`: jornada, replay idempotente e conflito de chave em `evidencias/v1.0.0/jornada-http.txt`.
- `scripts/validar-resiliencia.sh`: retry com 2 tentativas e 503 sem persistência em `evidencias/v1.0.0/resiliencia-http.txt`.
- JAR final: `motor-credito-final-1.0.0.jar` (SHA-256 em `docs/evidencias-v1.0.0/jar-sha256.txt`).
