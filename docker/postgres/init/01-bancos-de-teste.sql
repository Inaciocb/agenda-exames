-- Bancos usados só pelos testes JUnit do schema (plano 00, D7.1), separados do banco de desenvolvimento.
-- No Docker: a imagem do PostgreSQL roda este arquivo sozinha, mas só quando o volume está vazio
-- (primeira vez, ou depois de "docker compose down -v").
-- Na CI: um passo do ci.yml roda este mesmo arquivo com psql (plano 00, A3).

-- Recriado pelas migrations V1 e V2 a cada execução dos testes (D7.2).
CREATE DATABASE agenda_teste;

-- Só para o SEED-04: recebe a V1 sem a massa inicial (D7.4).
CREATE DATABASE agenda_teste_sem_seed;
