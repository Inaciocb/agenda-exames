#!/usr/bin/env bash
# Gera a aula (Markdown + PDF) sobre um commit, usando o agente "professor" do Claude Code.
# É chamado automaticamente pelo hook post-commit, em segundo plano.
# Para gerar à mão (ex.: um commit antigo):  ./scripts/aulas/gerar-aula.sh <hash>
#
# Precisa de: claude (Claude Code), pandoc (brew install pandoc) e Google Chrome.

set -uo pipefail

# Hooks rodados pelo IntelliJ não carregam o PATH do terminal: garante claude, pandoc e brew.
export PATH="$HOME/.local/bin:/opt/homebrew/bin:/usr/local/bin:$PATH"

ROOT=$(git rev-parse --show-toplevel) || exit 1
cd "$ROOT"

COMMIT=$(git rev-parse --short "${1:-HEAD}") || exit 1
DIR=docs/aulas
mkdir -p "$DIR"

# Não gera duas aulas para o mesmo commit.
if ls "$DIR"/aula-*-"$COMMIT".md >/dev/null 2>&1; then
    echo "Já existe aula para o commit $COMMIT."
    exit 0
fi

N=$(printf "%02d" $(( $(ls "$DIR"/aula-*.md 2>/dev/null | wc -l) + 1 )))
MD="$DIR/aula-$N-$COMMIT.md"

echo "$(date '+%H:%M:%S') Gerando aula $N sobre o commit $COMMIT..."

# O pedido vem antes das opções: --allowedTools aceita vários valores e "engoliria" o texto do pedido.
claude -p "Escreva a aula número $N sobre o commit $COMMIT e salve em $MD. Depois atualize $DIR/INDICE.md." \
    --agent professor \
    --permission-mode acceptEdits \
    --allowedTools "Read" "Glob" "Grep" "Write" "Edit" "Bash(git show *)" "Bash(git log *)" "Bash(git diff *)" \
    > /dev/null

if [ ! -f "$MD" ]; then
    echo "O professor não gerou $MD."
    exit 1
fi

# Markdown -> HTML (com estilo) -> PDF (pelo Chrome, sem precisar instalar LaTeX).
HTML="${MD%.md}.html"
PDF="${MD%.md}.pdf"
pandoc "$MD" --standalone --embed-resources \
    --css "scripts/aulas/estilo.css" \
    --metadata pagetitle="Aula $N" \
    -o "$HTML"

CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
"$CHROME" --headless --disable-gpu --no-pdf-header-footer --print-to-pdf-no-header \
    --print-to-pdf="$ROOT/$PDF" "file://$ROOT/$HTML" >/dev/null 2>&1

if [ -f "$PDF" ]; then
    rm -f "$HTML"
    echo "$(date '+%H:%M:%S') Aula pronta: $PDF"
    osascript -e "display notification \"Aula $N pronta: $(basename "$PDF")\" with title \"Agenda de exames\"" 2>/dev/null
else
    echo "PDF não gerado; a aula em Markdown está em $MD (e o HTML em $HTML)."
fi
