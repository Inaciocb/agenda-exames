# Spec 03: Agendamentos

## Objetivo
Agendar um exame para um paciente, numa sala, num horário, sem que a sala ou o paciente fiquem com dois exames ao mesmo tempo. É o coração do sistema: um conflito que passa vira paciente esperando e equipamento disputado.

## Rota
- `/agendamentos`: cria agendamento

## Dados de entrada
`pacienteId`, `salaId`, `tipoExameId`, `inicio`: todos obrigatórios.

## Dados de saída
Agendamento com `id`, `paciente {id, nome}`, `sala {id, nome}`, `tipoExame {id, nome, duracaoMinutos}`, `inicio`, `fim`, `status`, `motivoCancelamento`.

## Conceitos
- **fim** = `inicio` + duração do tipo de exame. Calculado, nunca informado pelo cliente.
- **Intervalo ocupado** de um agendamento: de `inicio` (incluso) até `fim` (excluso). Por isso um exame que termina às 09:15 não conflita com outro que começa às 09:15.
- **Sobreposição** entre A e B: `A.inicio < B.fim` e `B.inicio < A.fim`.
- **Agendamento que ocupa horário**: qualquer status, exceto `CANCELADO`.

## Critérios de aceite
Os exemplos partem da massa inicial do enunciado (agendamentos 1 a 4 em 2027-12-10).

**AG-01 Agendamento válido**
Quando agendo a paciente 3, Sala RX 1, Raio-X de tórax (15 min), às 2027-12-10T08:30,
então o agendamento é criado com `status: AGENDADO`, `fim: 2027-12-10T08:45:00` e `motivoCancelamento: null`, e a resposta traz nome do paciente, nome da sala e dados do tipo de exame.

**AG-02 Conflito de horário na mesma sala**
Dado que a Sala RX 1 tem exame de 08:00 a 08:15, quando agendo o paciente 4 na Sala RX 1 às 08:10,
então recebo **conflito** com uma mensagem que diz que a sala já tem exame entre 08:00 e 08:15.
Quando o novo horário colide com mais de um agendamento, a mensagem cita o que começa mais cedo. No exemplo, 08:10 a 08:25 colide com 08:00 a 08:15 e com 08:15 a 08:30, e a mensagem cita 08:00 a 08:15, como o PDF espera. [Decisão]

**AG-03 Encostar não é conflito**
Dado que a Sala US 1 tem exame de 09:00 a 09:30:
- quando agendo o paciente 1 na Sala US 1, Ultrassom (30 min), às 08:30 (termina 09:00), então é aceito;
- quando agendo o paciente 4 na Sala US 1, Raio-X (15 min), às 09:30, então é aceito.

**AG-04 Agendamento cancelado não ocupa a sala**
Dado que a Sala RX 1 tem um agendamento CANCELADO de 08:30 a 08:45, quando agendo a paciente 3 na Sala RX 1 às 08:30, então é aceito (é o exemplo do AG-01).

**AG-05 Paciente não pode estar em dois exames ao mesmo tempo**
Dado que a paciente 3 tem exame na Sala US 1 de 09:00 a 09:30, quando agendo a paciente 3 na Sala TC 1, Tomografia (20 min), às 09:20,
então recebo **conflito** com uma mensagem que diz que a paciente já tem exame entre 09:00 e 09:30 em outra sala.
Com mais de um conflito, vale a mesma regra do AG-02: a mensagem cita o que começa mais cedo.

**AG-06 Agendamento cancelado não ocupa o paciente**
Dado que o paciente 4 só tem um agendamento CANCELADO (08:30 a 08:45), quando agendo o paciente 4 na Sala US 1, Ultrassom, às 08:30, então é aceito.

**AG-07 Sala inativa**
Quando agendo o paciente 1 na Sala RX 2 (inativa) às 2027-12-10T10:00, então recebo **regra de negócio** com a mensagem "A sala 'Sala RX 2' está inativa".

**AG-08 Não agendar no passado**
Quando agendo com `inicio` anterior ao momento atual (ex.: 2025-01-10T08:00), então recebo **regra de negócio** com a mensagem "Não é permitido agendar no passado".
Um `inicio` igual ao momento atual também é recusado: o exame precisa começar depois de "agora". [Decisão]

**AG-09 Referências inexistentes**
Quando `pacienteId`, `salaId` ou `tipoExameId` não existem, então recebo **não encontrado** dizendo qual deles (ex.: "Sala 99 não encontrada"). [Decisão]

**AG-10 Campos obrigatórios e formato**
Quando omito qualquer campo de entrada ou envio `inicio` em formato inválido, então recebo **dados inválidos** indicando o campo.

**AG-11 Ordem das validações** [Decisão]
Quando uma requisição viola mais de uma regra, a resposta reporta a primeira nesta ordem: dados inválidos → não encontrado → passado → sala inativa → conflito de sala → conflito de paciente.
*Motivo: resposta previsível e testável; não adianta checar conflito de horário de uma sala que não pode ser usada.*

**AG-12 Concorrência**
Quando duas requisições conflitantes (mesma sala ou mesmo paciente, horários sobrepostos) chegam ao mesmo tempo, então no máximo uma é aceita; a outra recebe **conflito**.
Este critério só pode ser verificado por teste de integração com o PostgreSQL de verdade (constituição §3).

## Fora de escopo
Remarcar ou editar agendamento. Horário de funcionamento da clínica. Compatibilidade entre tipo de exame e sala.
