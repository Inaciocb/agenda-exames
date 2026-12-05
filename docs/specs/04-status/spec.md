# Spec 04: Status do agendamento

## Objetivo
Acompanhar o ciclo de vida do exame: agendado, confirmado, realizado ou cancelado. As transições são restritas para que o histórico faça sentido: um exame cancelado não volta, um exame realizado não é cancelado.

## Rota
- `/agendamentos/{id}/status`: muda o status

## Dados de entrada
`status` (obrigatório) e `motivoCancelamento` (obrigatório apenas para `CANCELADO`).

## Dados de saída
O agendamento completo, no mesmo formato da Spec 03 (inclui `id`, `status` e `motivoCancelamento`). [Decisão]
*Motivo: um formato só para "agendamento" em toda a API. O exemplo do PDF (`{id, status}`) é um subconjunto dele.*

## Máquina de estados

```
AGENDADO ──► CONFIRMADO ──► REALIZADO
   │              │
   └──► CANCELADO ◄┘
```

| De \ Para | AGENDADO | CONFIRMADO | REALIZADO | CANCELADO |
|---|---|---|---|---|
| AGENDADO | ✗ | ✓ | ✗ | ✓ (com motivo) |
| CONFIRMADO | ✗ | ✗ | ✓ | ✓ (com motivo) |
| REALIZADO | ✗ final | ✗ final | ✗ final | ✗ final |
| CANCELADO | ✗ final | ✗ final | ✗ final | ✗ final |

## Critérios de aceite

**ST-01 Confirmar**
Dado o agendamento 1 (AGENDADO), quando mudo para CONFIRMADO, então a resposta traz `id: 1` e `status: CONFIRMADO`.

**ST-02 Cancelar agendado, com motivo**
Dado um agendamento AGENDADO, quando mudo para CANCELADO com motivo "Paciente desistiu", então o status vira CANCELADO e o motivo é guardado e devolvido.

**ST-03 Realizar confirmado**
Dado um agendamento CONFIRMADO, quando mudo para REALIZADO, então o status vira REALIZADO.

**ST-04 Cancelar confirmado, com motivo**
Dado um agendamento CONFIRMADO, quando mudo para CANCELADO com motivo, então o status vira CANCELADO.

**ST-05 CANCELADO é final**
Dado o agendamento 4 (CANCELADO), quando mudo para CONFIRMADO (ou qualquer outro), então recebo **regra de negócio** com a mensagem "CANCELADO é um status final e não pode ser alterado".

**ST-06 REALIZADO é final**
Dado um agendamento REALIZADO, quando mudo para qualquer status, então recebo **regra de negócio** com a mensagem "REALIZADO é um status final e não pode ser alterado".

**ST-07 Transição não permitida**
Quando tento AGENDADO → REALIZADO, CONFIRMADO → AGENDADO ou qualquer transição fora da tabela, então recebo **regra de negócio** com uma mensagem que diz a transição recusada e as permitidas a partir do status atual (ex.: "Transição de AGENDADO para REALIZADO não permitida. Permitidas: CONFIRMADO, CANCELADO").

**ST-08 Cancelar exige motivo**
Dado o agendamento 3 (AGENDADO), quando mudo para CANCELADO sem motivo, com motivo vazio ou só com espaços, então recebo **regra de negócio** com a mensagem "O cancelamento exige um motivo".

**ST-09 Motivo só em cancelamento** [Decisão]
Quando envio `motivoCancelamento` preenchido numa transição que não é para CANCELADO, então recebo **regra de negócio** com a mensagem "O motivo só pode ser informado no cancelamento". Enviar `motivoCancelamento: null` (ou não enviar o campo) é aceito.
*Motivo: ignorar em silêncio esconderia um erro do cliente. A categoria é a mesma do ST-08 porque as duas regras dependem da combinação entre o status pedido e o motivo, não do formato do campo.*

**ST-10 Mesmo status**
Quando mudo um agendamento para o status que ele já tem (ex.: AGENDADO → AGENDADO), então recebo **regra de negócio** (é uma transição fora da tabela).

**ST-11 Agendamento inexistente**
Quando mudo o status de um id que não existe, então recebo **não encontrado**.

**ST-12 Status desconhecido ou ausente**
Quando envio `status` ausente ou com valor fora da lista (ex.: "ADIADO"), então recebo **dados inválidos** listando os valores aceitos.

**ST-13 Cancelar libera o horário**
Dado um agendamento cancelado, o horário dele volta a ficar livre para a sala e para o paciente (consequência de AG-04 e AG-06).

**ST-14 Ordem das validações** [Decisão]
Quando uma requisição viola mais de uma regra, a resposta reporta a primeira nesta ordem: dados inválidos (ST-12) → não encontrado (ST-11) → status final (ST-05, ST-06) → transição não permitida (ST-07, ST-10) → motivo (ST-08, ST-09).
Exemplos: o agendamento 4 (CANCELADO) para CANCELADO sem motivo recebe "CANCELADO é um status final"; um agendamento REALIZADO para CONFIRMADO com motivo recebe "REALIZADO é um status final".
*Motivo: mesma lógica do AG-11. Primeiro o formato da requisição (validado antes de ir ao banco), depois a existência do agendamento, e só então as regras, da mais geral (status final) para a mais específica (motivo).*

## Fora de escopo
Histórico de mudanças de status. Impedir REALIZADO antes do horário do exame (o enunciado não pede; fica registrado como melhoria).
