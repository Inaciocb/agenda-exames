---
description: Revisão independente das mudanças ainda não commitadas, contra spec, plano e constituição
argument-hint: <pasta da feature, ex. 01-pacientes>
---
Faça uma revisão crítica das mudanças ainda não commitadas (`git diff` e arquivos novos) da feature $ARGUMENTS.

Use um **subagente** que não participou da implementação, para que a revisão não seja feita por quem escreveu o código. Passe a ele: a constituição, a spec, o plan.md, o tasks.md e o diff.

O revisor deve procurar, com evidência (arquivo e linha):
- critério da spec não atendido ou atendido de forma diferente;
- violação da constituição (camadas, Lombok, Clock, ProblemDetail, migrations);
- caso de borda sem teste;
- teste que não testa de verdade o que diz testar;
- código além do que a tarefa pedia.

Apresente os achados do mais grave ao menos grave. Não corrija nada: o autor decide o que aceitar. Se não houver achados, diga isso.
