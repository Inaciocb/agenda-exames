# Spec 02: Salas e tipos de exame

## Objetivo
Cadastrar as salas da clínica e os tipos de exame. A sala diz onde o exame acontece e se pode receber agendamentos; o tipo de exame define a duração, que determina quando o agendamento termina.

## Rotas
- `/salas`: cadastra sala
- `/tipos-exame`: cadastra tipo de exame

## Dados
**Sala**
| Campo | Obrigatório | Regra |
|---|---|---|
| nome | sim | único, não vazio, até 150 caracteres [Decisão] |
| ativa | não | padrão `true` [Decisão] |

**Tipo de exame**
| Campo | Obrigatório | Regra |
|---|---|---|
| nome | sim | não vazio, até 150 caracteres [Decisão] |
| duracaoMinutos | sim | inteiro maior que zero |

## Critérios de aceite

**SAL-01 Cadastro de sala**
Quando cadastro a sala "Sala RM 1" com `ativa: true`, então ela é criada e a resposta traz o id, o nome e `ativa`.

**SAL-02 Sala ativa por padrão** [Decisão]
Quando cadastro uma sala sem informar `ativa`, então ela é criada como ativa.
*Motivo: o caso comum é cadastrar uma sala para usar.*

**SAL-03 Sala inativa**
Quando cadastro uma sala com `ativa: false`, então ela é criada inativa (e não aceitará agendamentos; ver AG-07).

**SAL-04 Nome obrigatório**
Quando omito o nome ou envio só espaços, então recebo **dados inválidos**.

**SAL-05 Nome único**
Dado que existe "Sala RX 1", quando cadastro outra sala "Sala RX 1", então recebo **conflito** com a mensagem "Já existe sala com este nome".

**SAL-06 Unicidade ignora maiúsculas e espaços nas pontas** [Decisão]
Dado que existe "Sala RX 1", quando cadastro " sala rx 1 ", então recebo **conflito**. O nome é salvo sem os espaços das pontas.
*Motivo: para quem agenda, são a mesma sala.*

**SAL-07 Tamanho máximo do nome** [Decisão]
Quando o nome da sala tem mais de 150 caracteres, então recebo **dados inválidos**.
*Motivo: é o limite da coluna no banco (V1); sem a regra, o excesso viraria erro interno.*

**TEX-01 Cadastro de tipo de exame**
Quando cadastro "Ressonância de joelho" com `duracaoMinutos: 40`, então ele é criado e a resposta traz id, nome e duração.

**TEX-02 Duração precisa ser maior que zero**
Quando cadastro com `duracaoMinutos` igual a 0, negativo ou ausente, então recebo **dados inválidos**.

**TEX-03 Nome obrigatório**
Quando omito o nome ou envio só espaços, então recebo **dados inválidos**.

**TEX-04 Tamanho máximo do nome** [Decisão]
Quando o nome do tipo de exame tem mais de 150 caracteres, então recebo **dados inválidos**.
*Motivo: o mesmo da SAL-07.*

## Fora de escopo
Editar, ativar/inativar ou listar salas e tipos. Restringir quais tipos de exame cada sala pode fazer (o enunciado não pede). Exigir nome único para tipo de exame (o enunciado não pede; fica como melhoria).
