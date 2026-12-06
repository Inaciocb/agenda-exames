# Aulas automáticas

A cada commit, o Git roda o hook `post-commit`, que chama `gerar-aula.sh` em segundo plano.
O script usa o agente `professor` do Claude Code para escrever uma aula sobre o commit e a converte para PDF:
- PDF: `docs/aulas/2-aulas-dos-commits/<pasta>/NN-<assunto>-<commit>.pdf`;
- Markdown: `docs/aulas/2-aulas-dos-commits/md/<pasta>/NN-<assunto>-<commit>.md`.

A `<pasta>` vem da branch (`feat/03-agendamentos` → `feature-03-agendamentos`; outras trocam `/` por `-`).
O número é o maior "Aula N" já escrito, mais um. As aulas seguem uma sequência:
o professor lê o `docs/aulas/INDICE.md` (o roteiro de estudo) e as aulas anteriores antes de escrever a próxima.

As aulas são material de estudo pessoal: a pasta `docs/aulas/` está no `.gitignore`.

## Instalação (uma vez)
```bash
brew install pandoc
cp scripts/aulas/post-commit .git/hooks/post-commit
chmod +x .git/hooks/post-commit scripts/aulas/gerar-aula.sh
```
O hook fica em `.git/hooks/`, que o Git não versiona. Por isso a cópia fica em `scripts/aulas/`.

## Uso
- Automático: faça o commit normalmente. A aula fica pronta em alguns minutos, e o macOS mostra uma notificação.
- Manual, para um commit antigo: `./scripts/aulas/gerar-aula.sh <hash>`.
- Acompanhar a geração: `tail -f /tmp/agenda-exames-aulas.log`.
