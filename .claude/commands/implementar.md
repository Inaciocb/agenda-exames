---
description: SDD passo 3 - implementa UMA tarefa do tasks.md, com testes, e explica o que fez
argument-hint: <pasta da feature> <número da tarefa, ex. 01-pacientes T3>
---
Implemente **somente** a tarefa indicada: $ARGUMENTS

1. Leia a constituição, a spec, o plan.md e o tasks.md da feature. Confira se as tarefas anteriores estão feitas.
2. Se a tarefa estiver marcada **[AUTOR]**: não escreva o código. Explique o que precisa ser feito, dê dicas e espere o autor escrever; depois revise o que ele escreveu.
3. Caso contrário:
   - escreva primeiro o teste que prova os critérios da tarefa, com o ID no `@DisplayName`;
   - implemente o mínimo para o teste passar, seguindo a constituição;
   - rode `cd backend && ./mvnw test` e mostre o resultado.
4. Não implemente nada além da tarefa. Se perceber algo faltando, anote como sugestão.
5. Não faça commit.
6. Termine com:
   - lista dos arquivos criados ou alterados;
   - explicação curta de cada arquivo, em português, para o autor entender;
   - 3 perguntas para o autor responder antes do commit;
   - a mensagem de commit sugerida.
