# Implantação e backup

Um servidor Linux com Docker. Motivos na ADR 0018; arquivos em `infra/producao/`.

## Antes de começar

- Servidor com Docker (Compose v2), `git`, `gpg` e `openssl`. Ponto de partida: 2 CPUs, 4 GB de memória e disco para o banco e os backups.
- Um endereço (ex.: `app.seuclube.com.br`) apontando para o servidor, com as portas 80 e 443 liberadas.
- Um servidor de e-mail com senha e cifra. Sem ele não há convite nem recuperação de senha pela tela.

## Pôr no ar

Com os dois repositórios do GitHub, lado a lado:

```bash
git clone https://github.com/iftx999/IA-FUT-BACK-END.git
git clone https://github.com/iftx999/IA-FUT-FRONT-END.git
cd IA-FUT-BACK-END/infra/producao
./preparar-ambiente.sh app.seuclube.com.br
echo 'PASTA_DO_FRONT=../../../IA-FUT-FRONT-END' >> .env   # só quando o front está em outra pasta
nano .env                                                # e-mail e chaves
docker compose up -d --build
docker compose run --rm backend criar-clube --time="Fortaleza" --serie=A --gestor="Ana Lima" --email=ana@clube.com.br
```

Depois do primeiro comando, **guarde a `BACKUP_SENHA` e uma cópia do `.env` fora do servidor**. Sem a senha não há como abrir um backup; sem a `WHATSAPP_CHAVE_DOS_DADOS`, se usada, os telefones gravados se perdem; sem a `SEGUNDO_FATOR_CHAVE`, quem ativou as duas etapas não entra.

Com IA: preencha `ANTHROPIC_API_KEY` e use `docker compose --profile ia up -d --build`. Veja antes as pendências da ADR 0013.

## Atualizar

```bash
./backup.sh && git pull && git -C ../../../IA-FUT-FRONT-END pull && docker compose up -d --build
```

Uma vez por mês, mesmo sem versão nova, traga as correções de segurança do sistema: `docker compose --profile ia build --no-cache`, depois `docker compose up -d` (com `--profile ia`, se usar a IA).

As migrações do banco rodam sozinhas e não voltam atrás: para desfazer, restaure o backup e suba a versão anterior.

## Backup

```bash
./backup.sh                                   # grava em infra/producao/backups
./restaurar.sh --testar backups/ARQUIVO       # restaura num banco provisório, confere e apaga
./restaurar.sh backups/ARQUIVO                # troca o banco em uso; o atual fica guardado
```

- Todo dia às 3 h, com `crontab -e`: `0 3 * * * /caminho/infra/producao/backup.sh >> /var/log/gestao-futebol-backup.log 2>&1`. Confira o registro: ninguém é avisado se falhar.
- Copie a pasta `backups` para outro lugar. O arquivo já sai cifrado.
- Teste uma cópia de vez em quando, e sempre antes de uma atualização grande.
- O `.env` e os certificados não entram no backup. Os certificados são refeitos sozinhos.
- Servidor novo: ponha o `.env` guardado na pasta, suba e rode `./restaurar.sh`.

## Configuração

Tudo o que está no `.env` chega ao back-end: qualquer variável de `application.yml` pode ser ajustada ali. As da implantação:

| Variável | Padrão | Para quê |
|---|---|---|
| `DOMINIO` | obrigatória | Endereço do site, sem `https://` |
| `LIMITE_SENHA`, `LIMITE_SENHA_FOLGA` | `20r/m`, 20 | Login e senha, por endereço de rede |
| `LIMITE_API`, `LIMITE_API_FOLGA` | `30r/s`, 200 | Resto da API, por endereço de rede |
| `BACKUP_DIAS` | 14 | Dias de guarda de cada backup |
| `SMTP_EXIGE_TLS` | true | Recusa servidor de e-mail sem cifra |

Valor com `$`, `#` ou espaço, como a senha do e-mail, vai entre aspas simples: `SPRING_MAIL_PASSWORD='a$b'`.

Aponte o domínio só para o endereço IPv4 do servidor. Na rede padrão do Docker, quem chega por IPv6 aparece todo com o mesmo endereço e dividiria um limite só.

## Conferir

`infra/producao/provar.sh` sobe tudo do zero em containers próprios, entra pelo navegador, faz backup, restaura, testa os limites e apaga o que criou. O CI roda o mesmo.

No servidor: `docker compose ps` (todos *healthy*) e `docker compose logs -f backend`.
