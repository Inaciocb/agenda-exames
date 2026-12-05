# Spec 00: Modelo de dados

## Objetivo
Definir a estrutura do banco que sustenta as Specs 01 a 06. Esta spec não tem endpoints: ela descreve o que o **banco** precisa guardar e garantir, para que as regras valham mesmo com erro na aplicação ou com requisições simultâneas (constituição §8).

## Escopo
- Tabelas para pacientes, salas, tipos de exame e agendamentos, com os campos das Specs 01 a 04.
- A massa inicial do PDF, carregada como descrito na Spec 06.
- Fora de escopo: entidades JPA e código Java (próxima etapa).

## Critérios de aceite

**MD-01 Schema só por migration**
O banco é criado do zero apenas pelas migrations do Flyway, ao subir a aplicação. Nenhuma tabela é criada pelo Hibernate (`ddl-auto: validate`).

**MD-02 Compatível com o mapeamento JPA**
Os tipos das colunas são os que o Hibernate espera para os tipos Java que serão usados (texto, data, data e hora sem fuso, número, booleano), para que o `validate` não falhe na próxima etapa.

**MD-03 Regras de dados garantidas pelo banco**
O banco recusa, mesmo que a aplicação deixe passar:
- CPF repetido ou fora do formato de 11 dígitos (PAC-02, PAC-07);
- nome vazio em paciente, sala e tipo de exame (PAC-08, SAL-04, TEX-03);
- nome de sala repetido, ignorando maiúsculas e minúsculas (SAL-05, SAL-06);
- duração de exame menor ou igual a zero (TEX-02);
- status fora dos quatro permitidos;
- CANCELADO sem motivo, e motivo em agendamento que não está CANCELADO (ST-08, ST-09);
- fim do agendamento antes ou igual ao início.

**MD-04 Sem sobreposição de horários, inclusive sob concorrência**
O banco recusa dois agendamentos não cancelados com horários sobrepostos na mesma sala (AG-02) ou para o mesmo paciente (AG-05), considerando o intervalo com início incluso e fim excluso (AG-03). A regra vale mesmo quando duas gravações acontecem ao mesmo tempo (AG-12).

**MD-05 Histórico preservado**
O horário de fim de cada agendamento fica gravado, e não é recalculado: se a duração de um tipo de exame mudar, os agendamentos já existentes não mudam.

**MD-06 Mudanças simultâneas detectadas**
Se duas pessoas alterarem o mesmo agendamento ao mesmo tempo, a segunda alteração é recusada, em vez de sobrescrever a primeira sem aviso.

**MD-07 Consulta da agenda do dia eficiente**
A busca de agendamentos por intervalo de início (Spec 05) não precisa percorrer a tabela inteira.

**MD-08 Massa inicial**
Os critérios da Spec 06 (SEED-01 a SEED-04) são atendidos.
