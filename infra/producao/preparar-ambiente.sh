#!/usr/bin/env bash
# Cria o .env de produção com segredos aleatórios. Nunca sobrescreve um que já exista.
# Uso: ./preparar-ambiente.sh app.exemplo.com.br
set -euo pipefail
cd "$(dirname "$0")"
dominio=${1:?informe o endereço do site, sem https://}
if [ -e .env ]; then
  echo "Já existe um .env aqui. Trocar os segredos perderia o acesso ao banco e aos backups; nada foi feito." >&2
  exit 1
fi
segredo() { openssl rand -hex 32; }
umask 077
cat >.env.novo <<FIM
DOMINIO=$dominio

# Gerados uma vez. Os do banco e da fila valem desde a criação dos volumes: trocar aqui não troca lá.
DB_ADMIN_PASSWORD=$(segredo)
DB_PASSWORD=$(segredo)
RABBITMQ_PASSWORD=$(segredo)
JWT_SEGREDO=$(segredo)
IA_TOKEN_SERVICO=$(segredo)

# Cifra a verificação em duas etapas. Não troque: quem já ativou deixaria de entrar.
SEGUNDO_FATOR_CHAVE=$(segredo)
# Perfis obrigados a usar, ex.: MEDICO,GESTOR (em aberto, ADR 0019).
SEGUNDO_FATOR_PERFIS=

# GUARDE UMA CÓPIA FORA DESTE SERVIDOR: sem esta senha, nenhum backup pode ser restaurado.
BACKUP_SENHA=$(segredo)
# Dias que cada backup fica guardado (em aberto: política de retenção, com o jurídico).
BACKUP_DIAS=14

# E-mail: sem servidor, não há convite nem recuperação de senha pela tela.
SPRING_MAIL_HOST=
SPRING_MAIL_PORT=587
SPRING_MAIL_USERNAME=
SPRING_MAIL_PASSWORD=
ALERTAS_EMAIL_REMETENTE=alertas@$dominio

# Dados esportivos (ADR 0011). Plano gratuito: API_FOOTBALL_DETALHES_EM_LOTE=false.
API_FOOTBALL_CHAVE=
API_FOOTBALL_DETALHES_EM_LOTE=true

# IA (ADR 0013): preencha e suba com --profile ia.
ANTHROPIC_API_KEY=
FIM
mv .env.novo .env
echo "Criado $(pwd)/.env. Preencha o e-mail e guarde a BACKUP_SENHA fora deste servidor."
