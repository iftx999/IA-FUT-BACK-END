#!/usr/bin/env bash
# Separa um commit deste projeto nos conteúdos dos dois repositórios do GitHub, sem enviar nada:
#   publicar-back   tudo, menos o front-end   -> iftx999/IA-FUT-BACK-END
#   publicar-front  só o front-end            -> iftx999/IA-FUT-FRONT-END
# Uso: infra/publicacao/preparar.sh [commit] [mensagem]
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
commit=$(git rev-parse "${1:-HEAD}")
mensagem=${2:-$(git log -1 --format=%B "$commit")}
aqui=infra/publicacao
GIT_INDEX_FILE=$(mktemp -u)
export GIT_INDEX_FILE
trap 'rm -f "$GIT_INDEX_FILE"' EXIT

# Põe no índice o conteúdo da entrada padrão.
por() { git update-index --add --cacheinfo "100644,$(git hash-object -w --stdin),$1"; }

gravar() {
  local ramo=$1 arvore pai=()
  arvore=$(git write-tree)
  if git rev-parse -q --verify "refs/heads/$ramo" >/dev/null; then
    pai=(-p "$ramo")
    if [ "$(git rev-parse "$ramo^{tree}")" = "$arvore" ]; then echo "$ramo: sem mudança"; return; fi
  fi
  git update-ref "refs/heads/$ramo" "$(git commit-tree "$arvore" "${pai[@]}" -m "$mensagem")"
  echo "$ramo: $(git rev-parse --short "$ramo"), $(git ls-tree -r --name-only "$ramo" | wc -l) arquivos"
}

git read-tree "$commit"
git rm -rq --cached frontend
por .github/workflows/ci.yml <"$aqui/ci-back.yml"
git show "$commit:.github/dependabot.yml" | sed '/ecosystem: npm/,/schedule/d' | por .github/dependabot.yml
gravar publicar-back

git read-tree "$commit:frontend"
git show "$commit:docs/api/openapi.json" | por contrato/openapi.json
git show "$commit:frontend/ng-openapi-gen.json" | sed 's#\.\./docs/api/openapi.json#contrato/openapi.json#' | por ng-openapi-gen.json
{ git show "$commit:frontend/.prettierignore"; echo 'contrato'; } | por .prettierignore
por .github/workflows/ci.yml <"$aqui/ci-front.yml"
git show "$commit:.github/dependabot.yml" | sed -e '/ecosystem: maven/,/schedule/d' -e 's#/frontend#/#' | por .github/dependabot.yml
por README.md <"$aqui/README-front.md"
gravar publicar-front
