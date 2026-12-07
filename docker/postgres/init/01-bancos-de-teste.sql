-- Bancos usados só pelos testes JUnit do schema (plano 00, D7.1), separados do banco de desenvolvimento.
-- No Docker: a imagem do PostgreSQL roda este arquivo sozinha, mas só quando o volume está vazio
-- (primeira vez, ou depois de "docker compose down -v").
-- Na CI: um passo do ci.yml roda este mesmo arquivo com psql (plano 00, A3).

-- Recriado pelas migrations V1 e V2 a cada execução dos testes (D7.2).
CREATE DATABASE agenda_teste;

-- Só para os testes da massa inicial (SEED-01 a SEED-04): recriado a cada teste, com ou sem a massa (D7.4, A9).
CREATE DATABASE agenda_teste_massa;
