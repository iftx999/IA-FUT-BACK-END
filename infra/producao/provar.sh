#!/usr/bin/env bash
# Prova a implantação do zero, em containers e volumes próprios, e apaga tudo no fim (T039).
# Uso: infra/producao/provar.sh   Precisa de Docker, gpg, curl e Node com as dependências do front-end.
set -euo pipefail
raiz=$(cd "$(dirname "$0")/../.." && pwd)
front=$(realpath -e "${PASTA_DO_FRONT:-$raiz/frontend}")
pasta=$(mktemp -d)
export PROJETO=${PROJETO:-gf-prova-implantacao} PORTA_HTTP=${PORTA_HTTP:-18080} PORTA_HTTPS=${PORTA_HTTPS:-18443}
export PASTA_DO_FRONT=$front VERSAO=prova
site=https://localhost:$PORTA_HTTPS
if [ -n "$(docker ps -aq --filter "label=com.docker.compose.project=$PROJETO")$(docker volume ls -q --filter "label=com.docker.compose.project=$PROJETO")" ]; then
  rm -rf "$pasta"
  echo "Sobrou algo de uma prova interrompida. Apague com: docker compose -p $PROJETO down -v" >&2
  echo "Ou use outro nome: PROJETO=outro-nome $0" >&2
  exit 1
fi

mkdir "$pasta/infra"
cp -r "$raiz/infra/producao" "$raiz/infra/postgres" "$pasta/infra/"
rm -rf "$pasta/infra/producao/.env" "$pasta/infra/producao/backups"
ln -s "$raiz/backend" "$raiz/ia-service" "$pasta/"
cd "$pasta/infra/producao"
# Se o computador desligar no meio, a prova não volta sozinha com ele.
{
  echo 'services:'
  for s in proxy web backend ia-service postgres rabbitmq; do echo "  $s: { restart: 'no' }"; done
} >docker-compose.override.yml

passo() { echo; echo "== $*"; }
falhou() { echo "FALHOU: $*" >&2; exit 1; }
ok() { echo "ok: $*"; }
fim() {
  saida=$?
  trap - EXIT
  [ $saida = 0 ] || docker compose logs --tail 15 backend web proxy 2>/dev/null || true
  [ ! -f .env ] || docker compose --profile ia down -v --remove-orphans >/dev/null 2>&1 || true
  rm -rf "$pasta"
  exit $saida
}
trap fim EXIT
codigo() { curl -sk -o /dev/null -w '%{http_code}' "$@"; }
esperar() {
  for _ in $(seq 1 90); do [ "$(codigo "$site/api/v1/auth/senha/politica")" = 200 ] && return; sleep 2; done
  falhou "o sistema não respondeu"
}

passo "Sem segredos, nada sobe"
if docker compose config >/dev/null 2>&1; then falhou "aceitou subir sem .env"; fi
./preparar-ambiente.sh localhost >/dev/null
[ "$(stat -c %a .env)" = 600 ] || falhou ".env legível por outros"
antes=$(sha256sum .env)
if ./preparar-ambiente.sh localhost 2>/dev/null; then falhou "sobrescreveu o .env"; fi
[ "$antes" = "$(sha256sum .env)" ] || falhou "mexeu no .env existente"
sed 's/^JWT_SEGREDO=.*/JWT_SEGREDO=/' .env >sem-segredo
if docker compose --env-file sem-segredo config >/dev/null 2>&1; then falhou "aceitou subir sem JWT_SEGREDO"; fi
rm sem-segredo
ok "segredos obrigatórios, aleatórios e preservados"

passo "Sobe do zero"
docker compose --profile ia build --quiet
docker compose up -d --quiet-pull >/dev/null 2>&1 || falhou "docker compose up"
esperar
ok "no ar"

passo "Portas e cabeçalhos"
abertas=$(docker ps -q --filter "label=com.docker.compose.project=$PROJETO" |
  xargs docker inspect --format '{{index .Config.Labels "com.docker.compose.service"}}{{range $p, $h := .HostConfig.PortBindings}} {{$p}}{{end}}' | grep ' ' | tr ' ' '\n' | sort | xargs)
[ "$abertas" = "443/tcp 80/tcp proxy" ] || falhou "portas abertas além do proxy: $abertas"
for caminho in /api/v1/docs /api/v1/swagger-ui.html; do
  [ "$(codigo "$site$caminho")" = 404 ] || falhou "$caminho exposto"
done
if curl -sk "$site/actuator/health" | grep -q '"status"'; then falhou "actuator exposto"; fi
[ "$(codigo "$site/api/v1/usuarios")" = 401 ] || falhou "API sem login deveria dar 401"
[[ $(codigo "http://localhost:$PORTA_HTTP/") = 308 ]] || falhou "HTTP não redireciona para HTTPS"
cabecalhos=$(curl -skI "$site/usuarios")
for c in strict-transport-security content-security-policy x-content-type-options x-frame-options referrer-policy; do
  grep -qi "^$c:" <<<"$cabecalhos" || falhou "falta o cabeçalho $c"
done
for s in backend web ia-service; do
  quem=$(docker compose --profile ia run --rm --no-deps -T --entrypoint id "$s" -u 2>/dev/null)
  [ "$quem" != 0 ] || falhou "$s roda como administrador"
done
ok "só o proxy abre portas; documentação e métricas fechadas; ninguém roda como administrador"

passo "Primeiro clube e primeiro acesso, no navegador"
saida=$(docker compose run --rm -T backend criar-clube --time=Fortaleza --serie=A --gestor="Ana Prova" --email=ana@prova.dev 2>&1) ||
  falhou "criar-clube: $saida"
link=$(grep -oE '/definir-senha#[A-Za-z0-9_-]+' <<<"$saida") || falhou "criar-clube não mostrou o link"
node "$front/infra/prova-no-navegador.mjs" "$site" "$link"
ok "convite, senha, login e telas sem violar a política de conteúdo"
[ "$(codigo -X POST -H 'Content-Type: application/json' -d '{"email":"ana@prova.dev"}' "$site/api/v1/auth/senha/esqueci")" = 503 ] ||
  falhou "sem servidor de e-mail, a recuperação deveria avisar (503)"
ok "sem servidor de e-mail, a tela avisa"

passo "Backup, teste da cópia e restauração"
dono="docker compose exec -T postgres psql -X -At -U gestao -d gestao_futebol -c"
./backup.sh "$pasta/copias"
arquivo=$(ls "$pasta"/copias/*.dump.gpg)
if grep -aqE 'PGDMP|ana@prova' "$arquivo"; then falhou "backup sem cifra"; fi
./restaurar.sh --testar "$arquivo"
head -c 20000 "$arquivo" >cortado.gpg
if ./restaurar.sh --testar cortado.gpg >/dev/null 2>&1; then falhou "aceitou cópia cortada"; fi
$dono "UPDATE usuario SET nome = 'Estragado'" >/dev/null
CONFIRMAR=sim ./restaurar.sh "$arquivo" >/dev/null 2>&1 || falhou "restauração"
esperar
[ "$($dono 'SELECT nome FROM usuario')" = "Ana Prova" ] || falhou "o dado não voltou"
sem_clube=$(docker compose exec -T postgres psql -X -At -U gestao_app -d gestao_futebol -c 'SELECT count(*) FROM usuario' | tail -1)
[ "$sem_clube" = 0 ] || falhou "a RLS não voltou: a aplicação lê $sem_clube usuário(s) sem clube definido"
guardados=$($dono "SELECT count(*) FROM pg_database WHERE datname LIKE 'antes_da_%'")
sobras=$($dono "SELECT count(*) FROM pg_database WHERE datname LIKE 'restauracao_%'")
[ "$guardados $sobras" = "1 0" ] || falhou "bancos guardados e sobras: $guardados $sobras"
docker compose stop postgres >/dev/null 2>&1
if ./backup.sh "$pasta/copias" >/dev/null 2>&1; then falhou "backup com o banco fora deu certo"; fi
[ "$(find "$pasta/copias" -type f | wc -l)" = 1 ] || falhou "backup que falhou deixou arquivo"
docker compose start postgres >/dev/null 2>&1
ok "cifrado, restaurável, com a RLS valendo, e a falha avisa"

passo "Limite por endereço de rede"
esperar
for i in $(seq 1 60); do
  codigo -X POST -H "X-Forwarded-For: 203.0.113.$i" -H 'Content-Type: application/json' \
    -d "{\"email\":\"p$i@prova.dev\",\"senha\":\"senha-errada-$i\"}" "$site/api/v1/auth/login"
  echo
done >codigos
sort codigos | uniq -c
grep -q 401 codigos && grep -q 429 codigos || falhou "endereço forjado escapou do limite"
curl -sk -X POST "$site/api/v1/auth/login" | grep -q '"status":429' || falhou "429 fora do formato da API"
[ "$(codigo "$site/")" = 200 ] || falhou "o limite derrubou o site"
ok "429 na rajada, mesmo com endereço forjado"

passo "Queda do back-end"
docker compose stop backend >/dev/null 2>&1
curl -sk "$site/api/v1/usuarios" | grep -q '"status":503' || falhou "sem aviso com o back-end fora"
ok "o site avisa que o sistema está fora"

echo; echo "IMPLANTAÇÃO PROVADA"
