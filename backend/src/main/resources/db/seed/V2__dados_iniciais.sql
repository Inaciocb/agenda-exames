-- V2: massa inicial fictícia do PDF (Spec 06).
-- Fica em db/seed, separada da estrutura: para um ambiente sem dados fictícios,
-- basta tirar "classpath:db/seed" de spring.flyway.locations.

INSERT INTO paciente (id, nome, cpf, data_nascimento, telefone, email) VALUES
    (1, 'Ana Paula Rocha',       '52998224725', '1988-03-14', '(11) 90000-0001', 'ana.rocha@exemplo.com'),
    (2, 'Bruno Henrique Lima',   '16899535009', '1975-11-02', '(11) 90000-0002', NULL),
    (3, 'Carla Mendes Souza',    '34281346058', '2001-07-23', NULL,              'carla.souza@exemplo.com'),
    (4, 'Diego Fernandes Alves', '71359820450', '1964-01-30', '(11) 90000-0004', NULL);

INSERT INTO sala (id, nome, ativa) VALUES
    (1, 'Sala RX 1', TRUE),
    (2, 'Sala US 1', TRUE),
    (3, 'Sala TC 1', TRUE),
    (4, 'Sala RX 2', FALSE);

INSERT INTO tipo_exame (id, nome, duracao_minutos) VALUES
    (1, 'Raio-X de tórax',           15),
    (2, 'Ultrassom de abdome total', 30),
    (3, 'Tomografia de crânio',      20);

INSERT INTO agendamento (id, paciente_id, sala_id, tipo_exame_id, inicio, fim, status, motivo_cancelamento) VALUES
    (1, 1, 1, 1, '2027-12-10 08:00:00', '2027-12-10 08:15:00', 'AGENDADO',   NULL),
    (2, 2, 1, 1, '2027-12-10 08:15:00', '2027-12-10 08:30:00', 'CONFIRMADO', NULL),
    (3, 3, 2, 2, '2027-12-10 09:00:00', '2027-12-10 09:30:00', 'AGENDADO',   NULL),
    (4, 4, 1, 1, '2027-12-10 08:30:00', '2027-12-10 08:45:00', 'CANCELADO',  'Paciente pediu para remarcar');

-- Os ids acima foram informados à mão, então o contador de cada tabela continua em 1.
-- Sem estes ajustes, o próximo cadastro tentaria o id 1 e daria erro de chave duplicada (SEED-02).
SELECT setval(pg_get_serial_sequence('paciente',    'id'), (SELECT max(id) FROM paciente));
SELECT setval(pg_get_serial_sequence('sala',        'id'), (SELECT max(id) FROM sala));
SELECT setval(pg_get_serial_sequence('tipo_exame',  'id'), (SELECT max(id) FROM tipo_exame));
SELECT setval(pg_get_serial_sequence('agendamento', 'id'), (SELECT max(id) FROM agendamento));
