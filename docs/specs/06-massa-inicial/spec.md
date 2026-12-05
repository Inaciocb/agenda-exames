# Spec 06: Massa inicial

## Objetivo
Popular o banco com os dados fictícios do PDF (4 pacientes, 4 salas, 3 tipos de exame, 4 agendamentos), para que a API possa ser conferida com os cenários do enunciado. Os critérios das Specs 03, 04 e 05 dependem desses dados.

## Decisão de como carregar [Decisão]
A massa fica numa **migration do Flyway separada das migrations de estrutura**:
- estrutura (tabelas, constraints, índices) em `db/migration`;
- massa fictícia em `db/seed`.

As duas pastas ficam listadas em `spring.flyway.locations` no ambiente local. Para um ambiente sem dados fictícios, basta tirar `db/seed` dessa lista, sem editar nenhuma migration (constituição §4).

*Alternativas descartadas: um script SQL manual depende de alguém lembrar de rodar; carregar os dados por código Java mistura dado de teste com a aplicação.*

## Critérios de aceite

**SEED-01 Banco vazio recebe a massa do PDF**
Dado um banco vazio, quando a aplicação sobe, então o banco contém exatamente os registros da massa inicial do PDF, com os mesmos ids e valores.

**SEED-02 Os próximos ids continuam depois da massa**
Depois da massa, o próximo paciente criado recebe `id: 5`, a próxima sala `id: 5`, o próximo tipo de exame `id: 4` e o próximo agendamento `id: 5`, como os cenários do PDF esperam (PAC-01 e AG-01).
*Por quê: a massa grava ids fixos; o contador de ids de cada tabela precisa ser reiniciado depois do maior id inserido, ou o próximo cadastro colidiria com o id 1.*

**SEED-03 A massa respeita as regras do banco**
A massa passa por todas as constraints da estrutura (ex.: o agendamento 4, CANCELADO, tem motivo; os agendamentos ativos da Sala RX 1 não se sobrepõem). Se algum dado violasse uma regra, a migration falharia e a aplicação não subiria.

**SEED-04 Estrutura sem massa**
Quando `db/seed` é retirado de `spring.flyway.locations`, a aplicação sobe com as tabelas vazias e funciona normalmente.

## Fora de escopo
Massas diferentes por ambiente. Recarregar a massa sem recriar o banco (para começar do zero: `docker compose down -v`).
