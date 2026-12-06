#!/usr/bin/env bash
# Gera a aula (Markdown + PDF) sobre um commit, usando o agente "professor" do Claude Code.
# É chamado automaticamente pelo hook post-commit, em segundo plano.
# Para gerar à mão (ex.: um commit antigo):  ./scripts/aulas/gerar-aula.sh <hash>
#
# Precisa de: claude (Claude Code), pandoc (brew install pandoc) e Google Chrome.
#
# Onde a aula fica (ver docs/aulas/INDICE.md):
#   docs/aulas/2-aulas-dos-commits/<pasta>/NN-<assunto>-<commit>.pdf      o PDF, para ler
#   docs/aulas/2-aulas-dos-commits/md/<pasta>/NN-<assunto>-<commit>.md    o Markdown
# <pasta> vem da branch: feat/03-agendamentos -> feature-03-agendamentos; outras branches
# trocam "/" por "-" (docs/readme-final -> docs-readme-final).

set -uo pipefail

# Hooks rodados pelo IntelliJ não carregam o PATH do terminal: garante claude, pandoc e brew.
export PATH="$HOME/.local/bin:/opt/homebrew/bin:/usr/local/bin:$PATH"

ROOT=$(git rev-parse --show-toplevel) || exit 1
cd "$ROOT"

COMMIT=$(git rev-parse --short "${1:-HEAD}") || exit 1
AULAS=docs/aulas
BASE=$AULAS/2-aulas-dos-commits

# Não gera duas aulas para o mesmo commit (procura em todas as pastas).
if find "$AULAS" -name "*-$COMMIT.md" 2>/dev/null | grep -q .; then
    echo "Já existe aula para o commit $COMMIT."
    exit 0
fi

# Pasta da feature, a partir da branch atual.
BRANCH=$(git branch --show-current)
case "$BRANCH" in
    feat/*) PASTA="feature-${BRANCH#feat/}" ;;
    "")     PASTA="sem-branch" ;;
    *)      PASTA=$(printf '%s' "$BRANCH" | tr '/' '-') ;;
esac
mkdir -p "$BASE/$PASTA" "$BASE/md/$PASTA"

# Próximo número: o maior "# Aula N" de todas as aulas (commits e temas), mais um.
ULTIMO=$(find "$AULAS" -name '*.md' ! -name INDICE.md -exec sed -n 's/^# Aula \([0-9][0-9]*\).*/\1/p' {} + 2>/dev/null \
    | sort -n | tail -1)
N=$(printf "%02d" $(( 10#${ULTIMO:-0} + 1 )))

echo "$(date '+%H:%M:%S') Gerando aula $N sobre o commit $COMMIT (pasta $PASTA)..."

# O pedido vem antes das opções: --allowedTools aceita vários valores e "engoliria" o texto do pedido.
claude -p "Escreva a aula número $N sobre o commit $COMMIT. Salve o Markdown em $BASE/md/$PASTA/$N-<assunto>-$COMMIT.md, trocando <assunto> por 3 a 7 palavras do tema, em minúsculas, sem acento, separadas por hífen. Depois atualize $AULAS/INDICE.md: na seção da pasta $BASE/$PASTA/ (crie a seção no fim da parte '2. Aulas dos commits' se ela não existir), acrescente a linha | $N | \`<nome do arquivo>.pdf\` | $COMMIT | título | conceitos novos |." \
    --agent professor \
    --permission-mode acceptEdits \
    --allowedTools "Read" "Glob" "Grep" "Write" "Edit" "Bash(git show *)" "Bash(git log *)" "Bash(git diff *)" \
    > /dev/null

MD=$(find "$BASE/md/$PASTA" -name "$N-*-$COMMIT.md" | head -1)
if [ -z "$MD" ]; then
    echo "O professor não gerou a aula em $BASE/md/$PASTA/."
    exit 1
fi

# Markdown -> HTML (com estilo) -> PDF (pelo Chrome, sem precisar instalar LaTeX).
NOME=$(basename "$MD" .md)
HTML="$BASE/md/$PASTA/$NOME.html"
PDF="$BASE/$PASTA/$NOME.pdf"
pandoc "$MD" --standalone --embed-resources \
    --resource-path "$BASE/md/$PASTA" \
    --css "scripts/aulas/estilo.css" \
    --metadata pagetitle="Aula $N" \
    -o "$HTML"

CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
"$CHROME" --headless --disable-gpu --no-pdf-header-footer --print-to-pdf-no-header \
    --print-to-pdf="$ROOT/$PDF" "file://$ROOT/$HTML" >/dev/null 2>&1

if [ -f "$PDF" ]; then
    rm -f "$HTML"
    echo "$(date '+%H:%M:%S') Aula pronta: $PDF"
    osascript -e "display notification \"Aula $N pronta: $NOME.pdf\" with title \"Agenda de exames\"" 2>/dev/null
else
    echo "PDF não gerado; a aula em Markdown está em $MD (e o HTML em $HTML)."
fi
