#!/usr/bin/env bash
# Restaura um backup.
#   ./restaurar.sh --testar arquivo.dump.gpg   restaura num banco provisório, confere e apaga. Não para nada.
#   ./restaurar.sh arquivo.dump.gpg            troca o banco em uso. O atual fica guardado com outro nome.
set -euo pipefail
testar=false
if [ "${1:-}" = --testar ]; then testar=true; shift; fi
arquivo=$(realpath -e "${1:?informe o arquivo do backup}")
source "$(dirname "$0")/comum.sh"
agora=$(date +%Y%m%d_%H%M%S)
novo="restauracao_$agora"

parado=false
limpar() {
  # Falhou no meio: o sistema volta com o banco que estava em uso.
  if $parado; then docker compose start backend || true; fi
  no_banco rm -f "/tmp/$novo" || true
  sql postgres "DROP DATABASE IF EXISTS $novo" || true
}
trap limpar EXIT
cifra --decrypt "$arquivo" | no_banco sh -c "umask 077; cat >/tmp/$novo"
sql postgres "CREATE DATABASE $novo TEMPLATE template0"
no_banco pg_restore -U "$dono" -d "$novo" --exit-on-error "/tmp/$novo"

clubes=$(sql "$novo" 'SELECT count(*) FROM clube')
versao=$(sql "$novo" 'SELECT max(version::int) FROM flyway_schema_history WHERE success')
com_rls=$(sql "$novo" "SELECT count(*) FROM pg_class WHERE relkind = 'r' AND relrowsecurity AND relnamespace = 'public'::regnamespace")
echo "Cópia íntegra: $clubes clube(s), versão $versao do banco, $com_rls tabelas com isolamento por clube."
[ "$com_rls" -gt 0 ] || { echo "Sem isolamento por clube: não vou usar esta cópia." >&2; exit 1; }
if $testar; then exit 0; fi

if [ "${CONFIRMAR:-}" != sim ]; then
  read -rp "Trocar o banco em uso por esta cópia? O que entrou depois dela deixa de aparecer. Digite sim: " resposta
  [ "$resposta" = sim ] || { echo "Nada foi trocado."; exit 1; }
fi
parado=true
docker compose stop backend
antes="antes_da_$novo"
sql postgres "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname IN ('$banco', '$novo')" >/dev/null
# Os dois nomes mudam juntos ou nenhum muda.
no_banco psql -X -q -v ON_ERROR_STOP=1 -U "$dono" -d postgres <<FIM
BEGIN;
ALTER DATABASE $banco RENAME TO $antes;
ALTER DATABASE $novo RENAME TO $banco;
COMMIT;
FIM
docker compose start backend
parado=false
echo "Pronto. O banco anterior ficou guardado como $antes. Quando não precisar mais dele:"
echo "  docker compose exec postgres dropdb -U $dono $antes"
