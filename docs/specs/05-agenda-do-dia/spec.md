# Spec 05: Agenda do dia

## Objetivo
Permitir que a recepção veja os exames de um dia, opcionalmente de uma sala e/ou de um status, em ordem de horário e em páginas.

## Rota
- `/agendamentos?data=2027-12-10&salaId=1&status=AGENDADO&page=0&size=20`

## Parâmetros
| Parâmetro | Obrigatório | Padrão |
|---|---|---|
| data | sim | n/a |
| salaId | não | todas as salas |
| status | não | todos os status, inclusive CANCELADO |
| page | não | 0 |
| size | não | 20 |

## Formato da resposta
```json
{ "conteudo": [ /* agendamentos, mesmo formato da Spec 03 */ ],
  "pagina": 0, "tamanho": 20, "totalElementos": 3, "totalPaginas": 1 }
```

## Critérios de aceite

**AGD-01 Agenda do dia de uma sala**
Quando consulto `data=2027-12-10&salaId=1&page=0&size=20`, então recebo os agendamentos 1, 2 e 4, nessa ordem, com `totalElementos: 3` e `totalPaginas: 1`.

**AGD-02 Cancelados aparecem quando não há filtro de status**
No exemplo do AGD-01, o agendamento 4 (CANCELADO) aparece com seu motivo.

**AGD-03 Filtro por status**
Quando consulto `data=2027-12-10&status=AGENDADO`, então recebo só os agendamentos AGENDADO do dia (1 e 3), ordenados pelo início.

**AGD-04 Filtros combinados**
Quando consulto `data=2027-12-10&salaId=1&status=CONFIRMADO`, então recebo só o agendamento 2.

**AGD-05 Sem filtros opcionais**
Quando consulto só `data=2027-12-10`, então recebo os quatro agendamentos do dia, ordenados pelo início (1, 2, 4, 3).

**AGD-06 Ordem estável** [Decisão]
Agendamentos com o mesmo início (possível em salas diferentes) são desempatados pelo id, para que a paginação não repita nem pule itens.

**AGD-07 Paginação**
Quando consulto com `size=2&page=1` a data do AGD-05, então recebo o 3º e o 4º agendamentos, com `pagina: 1`, `tamanho: 2`, `totalElementos: 4`, `totalPaginas: 2`.

**AGD-08 Limites da paginação** [Decisão]
`page` negativo, `size` menor que 1 ou maior que 100 → **dados inválidos**.

**AGD-09 O que é "do dia"** [Decisão]
Um agendamento pertence ao dia em que começa (de 00:00 inclusive até 00:00 do dia seguinte exclusive).

**AGD-10 Dia sem agendamentos**
Quando consulto uma data sem agendamentos, então recebo `conteudo: []` e `totalElementos: 0`.

**AGD-11 Parâmetros inválidos**
Quando omito `data`, ou envio `data`, `status` ou `salaId` em formato inválido, então recebo **dados inválidos** indicando o parâmetro.

**AGD-12 Sala inexistente no filtro** [Decisão]
Quando filtro por um `salaId` que não existe, então recebo lista vazia (é um filtro, não uma busca da sala).
