#!/usr/bin/env bash
# Testa as migrations e as regras garantidas pelo banco (constituição §8).
# Cria um banco separado (agenda_teste_script), aplica V1 e V2 e tenta cada caso.
# Não mexe no banco da aplicação (agenda_exames) nem no histórico do Flyway.
#
# Uso, na raiz do projeto, com o container rodando:
#   ./scripts/testar-banco.sh
#
# Para usar outro PostgreSQL, troque o comando base:
#   PSQL_BASE="psql -h localhost -p 5433 -U agenda" ./scripts/testar-banco.sh

set -u
cd "$(dirname "$0")/.."

PSQL_BASE=${PSQL_BASE:-"docker exec -i agenda-exames-db psql -U agenda"}
# Nome próprio: o agenda_teste é dos testes JUnit do schema, e este script apaga o seu banco no fim.
DB=agenda_teste_script
V1=backend/src/main/resources/db/migration/V1__criar_tabelas.sql
V2=backend/src/main/resources/db/seed/V2__dados_iniciais.sql

passou=0
falhou=0

# Roda SQL (lido da entrada padrão) no banco de teste; para no primeiro erro.
sql() { $PSQL_BASE -d "$DB" -q -v ON_ERROR_STOP=1 "$@"; }

ok()    { echo "  ✅ $1"; passou=$((passou + 1)); }
erro()  { echo "  ❌ $1"; echo "     $2"; falhou=$((falhou + 1)); }

# Cada caso roda dentro de BEGIN ... ROLLBACK: nenhum caso afeta o seguinte.
deve_aceitar() {
    local descricao=$1 comando=$2 saida
    if saida=$(printf 'BEGIN;\n%s\nROLLBACK;\n' "$comando" | sql 2>&1); then
        ok "$descricao"
    else
        erro "$descricao" "esperava sucesso, veio: $(echo "$saida" | grep ERROR | head -1)"
    fi
}

deve_recusar() {
    local descricao=$1 regra=$2 comando=$3 saida
    if saida=$(printf 'BEGIN;\n%s\nROLLBACK;\n' "$comando" | sql 2>&1); then
        erro "$descricao" "esperava recusa pela regra $regra, mas o banco aceitou"
    elif echo "$saida" | grep -q "$regra"; then
        ok "$descricao  (recusado por $regra)"
    else
        erro "$descricao" "recusado, mas por outro motivo: $(echo "$saida" | grep ERROR | head -1)"
    fi
}

echo "== Preparando o banco $DB"
$PSQL_BASE -d postgres -q -c "DROP DATABASE IF EXISTS $DB;" -c "CREATE DATABASE $DB;" >/dev/null || exit 1
sql < "$V1" >/dev/null || { echo "V1 falhou"; exit 1; }
sql < "$V2" >/dev/null || { echo "V2 falhou"; exit 1; }
echo "  V1 e V2 aplicadas"

# Atalho para inserir agendamento: paciente, sala, tipo, início, fim, status, motivo
ag() { echo "INSERT INTO agendamento (paciente_id, sala_id, tipo_exame_id, inicio, fim, status, motivo_cancelamento) VALUES ($1, $2, $3, '2027-12-10 $4', '2027-12-10 $5', '$6', $7);"; }

# SEED-01: compara cada tabela, linha a linha e campo a campo, com a massa do PDF.
# As linhas viram um texto só ("campo|campo;campo|campo"), em ordem de id; NULL vira "NULL".
# Em caso de diferença, o script não imprime os valores (o paciente tem CPF): rode a consulta à mão.
confere_massa() {
    local tabela=$1 consulta=$2 esperado=$3 obtido
    obtido=$(echo "$consulta" | sql -tA)
    [ "$obtido" = "$esperado" ] && ok "SEED-01: $tabela com os ids e valores do PDF" \
                                || erro "SEED-01: $tabela" "valores diferentes do PDF"
}

# SEED-02: insere uma linha nova (desfeita no ROLLBACK) e devolve o id que o banco gerou.
proximo_id() { printf "BEGIN;\n%s RETURNING id;\nROLLBACK;\n" "$1" | sql -tA | head -1; }

confere_proximo() {
    local tabela=$1 esperado=$2 obtido=$3
    [ "$obtido" = "$esperado" ] && ok "SEED-02: próximo id de $tabela é $esperado" \
                                || erro "SEED-02: $tabela" "esperava id $esperado, veio: $obtido"
}

echo
echo "== Massa inicial (Spec 06)"
confere_massa paciente \
  "SELECT string_agg(concat_ws('|', id, nome, cpf, data_nascimento, coalesce(telefone, 'NULL'), coalesce(email, 'NULL')), ';' ORDER BY id) FROM paciente;" \
  "1|Ana Paula Rocha|52998224725|1988-03-14|(11) 90000-0001|ana.rocha@exemplo.com;2|Bruno Henrique Lima|16899535009|1975-11-02|(11) 90000-0002|NULL;3|Carla Mendes Souza|34281346058|2001-07-23|NULL|carla.souza@exemplo.com;4|Diego Fernandes Alves|71359820450|1964-01-30|(11) 90000-0004|NULL"
confere_massa sala \
  "SELECT string_agg(concat_ws('|', id, nome, ativa::text), ';' ORDER BY id) FROM sala;" \
  "1|Sala RX 1|true;2|Sala US 1|true;3|Sala TC 1|true;4|Sala RX 2|false"
confere_massa tipo_exame \
  "SELECT string_agg(concat_ws('|', id, nome, duracao_minutos), ';' ORDER BY id) FROM tipo_exame;" \
  "1|Raio-X de tórax|15;2|Ultrassom de abdome total|30;3|Tomografia de crânio|20"
confere_massa agendamento \
  "SELECT string_agg(concat_ws('|', id, paciente_id, sala_id, tipo_exame_id, inicio, fim, status, coalesce(motivo_cancelamento, 'NULL')), ';' ORDER BY id) FROM agendamento;" \
  "1|1|1|1|2027-12-10 08:00:00|2027-12-10 08:15:00|AGENDADO|NULL;2|2|1|1|2027-12-10 08:15:00|2027-12-10 08:30:00|CONFIRMADO|NULL;3|3|2|2|2027-12-10 09:00:00|2027-12-10 09:30:00|AGENDADO|NULL;4|4|1|1|2027-12-10 08:30:00|2027-12-10 08:45:00|CANCELADO|Paciente pediu para remarcar"

confere_proximo paciente    5 "$(proximo_id "INSERT INTO paciente (nome, cpf, data_nascimento) VALUES ('Elisa Martins Costa', '90512738602', '1990-05-05')")"
confere_proximo sala        5 "$(proximo_id "INSERT INTO sala (nome) VALUES ('Sala RM 1')")"
confere_proximo tipo_exame  4 "$(proximo_id "INSERT INTO tipo_exame (nome, duracao_minutos) VALUES ('Ressonância de joelho', 40)")"
confere_proximo agendamento 5 "$(proximo_id "$(ag 3 1 1 08:30 08:45 AGENDADO NULL | sed 's/;$//')")"

echo
echo "== Conflito de horário (Spec 03)"
deve_aceitar "AG-04: horário de agendamento CANCELADO fica livre na sala"  "$(ag 3 1 1 08:30 08:45 AGENDADO NULL)"
deve_recusar "AG-02: sala ocupada (RX 1, 08:10 colide com 08:00-08:15)"  ex_agendamento_sala     "$(ag 4 1 1 08:10 08:25 AGENDADO NULL)"
deve_aceitar "AG-03: terminar quando o outro começa (US 1, 08:30-09:00)"    "$(ag 1 2 2 08:30 09:00 AGENDADO NULL)"
deve_aceitar "AG-03: começar quando o outro termina (US 1, 09:30-09:45)"    "$(ag 4 2 1 09:30 09:45 AGENDADO NULL)"
deve_recusar "AG-05: paciente já tem exame em outra sala (09:20)"           ex_agendamento_paciente "$(ag 3 3 3 09:20 09:40 AGENDADO NULL)"
deve_aceitar "AG-06: agendamento CANCELADO não ocupa o paciente"            "$(ag 4 2 2 08:30 09:00 AGENDADO NULL)"
deve_aceitar "ST-13: cancelar libera o horário" \
  "UPDATE agendamento SET status = 'CANCELADO', motivo_cancelamento = 'teste' WHERE id = 1; $(ag 4 1 1 08:00 08:15 AGENDADO NULL)"

echo
echo "== Status e motivo (Spec 04)"
deve_recusar "ST-08: CANCELADO sem motivo"              ck_agendamento_motivo "UPDATE agendamento SET status = 'CANCELADO' WHERE id = 3;"
deve_recusar "ST-08: CANCELADO com motivo só de espaços" ck_agendamento_motivo "UPDATE agendamento SET status = 'CANCELADO', motivo_cancelamento = '   ' WHERE id = 3;"
deve_recusar "ST-09: motivo em status que não é CANCELADO" ck_agendamento_motivo "UPDATE agendamento SET motivo_cancelamento = 'x' WHERE id = 1;"
deve_recusar "Status fora da lista (ADIADO)"            ck_agendamento_status  "UPDATE agendamento SET status = 'ADIADO' WHERE id = 1;"
deve_recusar "Fim antes do início"                      ck_agendamento_intervalo "$(ag 1 3 1 10:15 10:00 AGENDADO NULL)"
deve_recusar "Fim igual ao início"                      ck_agendamento_intervalo "$(ag 1 3 1 10:15 10:15 AGENDADO NULL)"

echo
echo "== Pacientes (Spec 01)"
# Duas barreiras: VARCHAR(11) recusa o CPF com máscara (14 caracteres) e o CHECK recusa
# 11 caracteres que não são todos dígitos.
deve_recusar "PAC-02: CPF com máscara não é gravado (tamanho)"   "too long"              "INSERT INTO paciente (nome, cpf, data_nascimento) VALUES ('Teste', '168.995.350-09', '1990-01-01');"
deve_recusar "PAC-02: CPF com 11 caracteres não numéricos"       ck_paciente_cpf_formato "INSERT INTO paciente (nome, cpf, data_nascimento) VALUES ('Teste', '168995350-9', '1990-01-01');"
deve_recusar "PAC-07: CPF repetido"                     uk_paciente_cpf         "INSERT INTO paciente (nome, cpf, data_nascimento) VALUES ('Teste', '16899535009', '1990-01-01');"
deve_recusar "PAC-08: nome só com espaços"              ck_paciente_nome        "INSERT INTO paciente (nome, cpf, data_nascimento) VALUES ('   ', '90512738602', '1990-01-01');"

echo
echo "== Salas e tipos de exame (Spec 02)"
deve_recusar "SAL-06: nome repetido ignorando maiúsculas" uk_sala_nome         "INSERT INTO sala (nome) VALUES ('sala rx 1');"
deve_recusar "SAL-06: nome com espaço no início"        ck_sala_nome_sem_espacos "INSERT INTO sala (nome) VALUES (' Sala RM 1');"
deve_recusar "SAL-06: nome com espaço no fim"           ck_sala_nome_sem_espacos "INSERT INTO sala (nome) VALUES ('Sala RM 1 ');"
deve_aceitar "SAL-02: sala sem 'ativa' nasce ativa" \
  "INSERT INTO sala (nome) VALUES ('Sala RM 1'); DO \$\$ BEGIN IF NOT (SELECT ativa FROM sala WHERE nome = 'Sala RM 1') THEN RAISE EXCEPTION 'nasceu inativa'; END IF; END \$\$;"
# O nome da constraint vai entre aspas na busca: "ck_sala_nome" sem aspas também casaria com
# ck_sala_nome_sem_espacos. O nome vazio ('') só viola ck_sala_nome; o só com espaços viola as duas,
# e o PostgreSQL confere as CHECK em ordem alfabética, então reporta ck_sala_nome primeiro.
deve_recusar "SAL-04: nome de sala vazio"               '"ck_sala_nome"'       "INSERT INTO sala (nome) VALUES ('');"
deve_recusar "SAL-04: nome de sala só com espaços"      '"ck_sala_nome"'       "INSERT INTO sala (nome) VALUES ('   ');"
deve_recusar "TEX-03: nome de tipo de exame vazio"      ck_tipo_exame_nome     "INSERT INTO tipo_exame (nome, duracao_minutos) VALUES ('', 15);"
deve_recusar "TEX-03: nome de tipo de exame só com espaços" ck_tipo_exame_nome "INSERT INTO tipo_exame (nome, duracao_minutos) VALUES ('   ', 15);"
deve_recusar "TEX-02: duração zero"                     ck_tipo_exame_duracao  "INSERT INTO tipo_exame (nome, duracao_minutos) VALUES ('Teste', 0);"
deve_recusar "TEX-02: duração negativa"                 ck_tipo_exame_duracao  "INSERT INTO tipo_exame (nome, duracao_minutos) VALUES ('Teste', -5);"

echo
echo "== Concorrência (AG-12): duas transações gravam conflito ao mesmo tempo"
# A sessão A grava na Sala TC 1 e segura a transação aberta por 2 s (em segundo plano).
# A sessão B tenta gravar um horário sobreposto na mesma sala nesse meio-tempo.
# O banco faz a B esperar o fim da A e, quando a A confirma, recusa a B.
( printf "BEGIN;\n%s\nSELECT pg_sleep(2);\nCOMMIT;\n" "$(ag 2 3 3 12:00 12:20 AGENDADO NULL)" | sql >/dev/null 2>&1; ) &
sleep 0.5
if saida=$(printf "%s\n" "$(ag 3 3 3 12:10 12:30 AGENDADO NULL)" | sql 2>&1); then
    erro "AG-12: a segunda gravação deveria ser recusada" "o banco aceitou as duas"
else
    echo "$saida" | grep -q ex_agendamento_sala && ok "AG-12: a segunda gravação esperou a primeira e foi recusada" \
                                              || erro "AG-12" "recusada por outro motivo: $(echo "$saida" | grep ERROR | head -1)"
fi
wait

echo
echo "== Resultado: $passou passaram, $falhou falharam"
$PSQL_BASE -d postgres -q -c "DROP DATABASE IF EXISTS $DB;" >/dev/null
[ "$falhou" -eq 0 ]
