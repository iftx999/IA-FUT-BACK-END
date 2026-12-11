#!/usr/bin/env bash
# Refaz as listas travadas (versão exata e hash de cada pacote, inclusive os indiretos). Rode ao mudar o
# pyproject.toml. Só aceita versões com 7 dias ou mais: pacote adulterado costuma ser descoberto antes disso.
# Para uma correção de segurança urgente: DIAS=0 ./travar.sh
set -euo pipefail
cd "$(dirname "$0")"
ambiente=$(mktemp -d)
trap 'rm -rf "$ambiente"' EXIT
python3 -m venv "$ambiente"
"$ambiente/bin/pip" -q install pip-tools==7.7.0
limite=$(date -u -d "${DIAS:-7} days ago" +%Y-%m-%dT%H:%M:%SZ)
export CUSTOM_COMPILE_COMMAND=./travar.sh
travar() {
  "$ambiente/bin/pip-compile" -q --strip-extras --allow-unsafe --generate-hashes --no-emit-options \
    --pip-args="--uploaded-prior-to=$limite" "$@" pyproject.toml
}
travar --build-deps-for=wheel -o requirements.txt
travar --build-deps-for=editable --extra=dev -c requirements.txt -o requirements-dev.txt
