---
description: SDD passo 1 - escreve o plan.md de uma feature a partir da spec (sem código)
argument-hint: <pasta da feature em docs/specs, ex. 01-pacientes>
---
Feature: docs/specs/$ARGUMENTS

Escreva o `plan.md` desta feature. **Não escreva nem altere código.**

1. Leia `docs/specs/00-constituicao.md`, a `spec.md` da feature e as specs das quais ela depende. Veja também o código e as migrations que já existem.
2. Escreva `docs/specs/$ARGUMENTS/plan.md` com:
   - **Componentes**: classes, pacotes, tabelas e endpoints que serão criados ou alterados, e a camada de cada um.
   - **Decisões técnicas**: para cada uma, a escolha, as alternativas consideradas e o motivo (inclusive códigos HTTP de cada categoria de erro).
   - **Rastreabilidade**: tabela "critério da spec → componente que o implementa → teste que o verifica". Todo critério precisa aparecer.
   - **Riscos e dúvidas**: o que a spec não responde.
3. Se encontrar um conflito com a constituição ou uma ambiguidade na spec, **pare e pergunte** em vez de decidir sozinho.
4. Termine com um resumo curto, em português, das decisões que o autor precisa aprovar.
