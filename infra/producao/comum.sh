# Usado por backup.sh e restaurar.sh: entra na pasta e lê do .env só o que os dois precisam.
cd "$(dirname "${BASH_SOURCE[0]}")"
umask 077
[ -f .env ] || { echo "Falta o .env. Rode preparar-ambiente.sh." >&2; exit 1; }
do_env() { grep -E "^$1=" .env | tail -1 | cut -d= -f2- || true; }
banco=$(do_env DB_NAME); banco=${banco:-gestao_futebol}
dono=$(do_env DB_ADMIN_USER); dono=${dono:-gestao}
senha=$(do_env BACKUP_SENHA)
[ -n "$senha" ] || { echo "Falta BACKUP_SENHA no .env." >&2; exit 1; }
# A senha vai por um descritor, nunca na linha de comando.
cifra() { gpg --batch --yes --quiet --no-symkey-cache --pinentry-mode loopback --passphrase-fd 3 "$@" 3<<<"$senha"; }
no_banco() { docker compose exec -T postgres "$@"; }
sql() { no_banco psql -X -q -At -v ON_ERROR_STOP=1 -U "$dono" -d "$1" -c "$2"; }
