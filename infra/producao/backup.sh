#!/usr/bin/env bash
# Copia o banco inteiro, cifrado (AES-256). Uso: ./backup.sh [pasta]   (padrão: ./backups)
# Sai com erro se algo falhar, e só apaga os vencidos depois de uma cópia nova boa.
set -euo pipefail
pasta=$(realpath -m "${1:-$(dirname "$0")/backups}")
source "$(dirname "$0")/comum.sh"
dias=$(do_env BACKUP_DIAS); dias=${dias:-14}
[[ $dias =~ ^[0-9]+$ ]] || { echo "BACKUP_DIAS precisa ser um número." >&2; exit 1; }
mkdir -p "$pasta"
destino="$pasta/gestao-futebol-$(date +%Y%m%d-%H%M%S).dump.gpg"
trap 'rm -f "$destino.parcial"' EXIT
no_banco pg_dump -U "$dono" -d "$banco" --format=custom |
  cifra --symmetric --cipher-algo AES256 --output "$destino.parcial"
# Decifra e lê o índice: um arquivo cortado não passa daqui.
cifra --decrypt "$destino.parcial" | no_banco sh -c 'cat >/tmp/conferir && pg_restore --list /tmp/conferir >/dev/null; s=$?; rm -f /tmp/conferir; exit $s'
mv "$destino.parcial" "$destino"
find "$pasta" -maxdepth 1 -type f -name 'gestao-futebol-*.dump.gpg' -mtime "+$dias" -delete
echo "Backup pronto: $destino ($(du -h "$destino" | cut -f1))"
