---
description: SDD passo 2 - quebra o plan.md em tarefas pequenas e testáveis (sem código)
argument-hint: <pasta da feature em docs/specs, ex. 01-pacientes>
---
Feature: docs/specs/$ARGUMENTS

A partir do `plan.md` aprovado, escreva `docs/specs/$ARGUMENTS/tasks.md`. **Não escreva código.**

Cada tarefa precisa ter:
- número e título curto (`T1 - ...`);
- critérios da spec que cobre (IDs);
- arquivos que cria ou altera;
- como verificar: qual teste prova que está pronta;
- mensagem de commit sugerida (Conventional Commits, em português).

Regras:
- Cada tarefa é pequena o bastante para um commit e para o autor revisar o diff em poucos minutos.
- Ordem: de baixo para cima (banco → domínio → repository → service → controller).
- Marque com **[AUTOR]** as tarefas que o autor deve escrever à mão (regras de negócio centrais e testes delas), para que ele pratique e domine o núcleo do sistema. As demais o Claude implementa.
- Inclua uma caixa `- [ ]` por tarefa, para marcar o progresso.
