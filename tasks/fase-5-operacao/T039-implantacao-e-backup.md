# T039 · Implantação e backup

- **Fase:** 5
- **Depende de:** T037, T038
- **Status:** concluída (falta o CI verde e escolher o servidor)

## Contexto

O sistema só roda no computador de quem desenvolve. Faltam as imagens do back-end e do site, o HTTPS, o limite de requisições por endereço de rede que a ADR 0017 deixou para o proxy, e um backup que se saiba restaurar.

## Objetivo

Pôr o sistema no ar em um servidor com Docker seguindo um roteiro curto, com segredos próprios, HTTPS e backup cifrado testado.

## Escopo

- Imagens do back-end e do site, sem rodar como administrador.
- Um arquivo de composição de produção: só o proxy abre portas; sem segredo configurado, não sobe.
- HTTPS automático, cabeçalhos de segurança e limite por endereço de rede, mais rígido nas rotas de senha.
- Script que cria o arquivo de ambiente com segredos aleatórios.
- Backup cifrado com prazo de guarda, restauração que preserva o banco atual e teste da cópia sem tocar nele.
- Prova automática de tudo isso, que também roda no CI.

## Fora de escopo

- Contratar servidor, domínio e e-mail. Envio do backup para outro local (decisão em aberto). Alta disponibilidade, monitoramento externo, publicação automática.

## Critérios de aceite

- [x] Com um servidor vazio, o roteiro leva até o login do primeiro gestor.
- [x] Só as portas 80 e 443 ficam abertas; banco, fila, métricas e documentação da API não respondem de fora.
- [x] Excesso de tentativas de um endereço nas rotas de senha recebe 429, e um `X-Forwarded-For` forjado não escapa do limite.
- [x] O site abre sem violar a própria política de segurança de conteúdo.
- [x] O backup é cifrado, restaura os dados com a RLS valendo e falha com aviso quando algo dá errado.
- [x] Faltando um segredo, nada sobe.

## Testes

- `infra/producao/provar.sh`: sobe do zero em containers próprios e confere os critérios acima, inclusive pelo navegador.
- `CanalEmailSmtpTest`: servidor de e-mail vazio no `.env` vale como sem servidor.

## Definição de pronto

Critérios marcados, prova passando e roteiro em `docs/14-implantacao.md`.

## Notas da execução

- Decisões na ADR 0018; roteiro em `docs/14-implantacao.md`.
- Premissas configuráveis a confirmar: 20 tentativas de acesso por minuto e por endereço, 30 requisições por segundo no resto da API, 14 dias de guarda do backup.
- A prova passou no computador de desenvolvimento, com certificado local. Não foram testados: servidor real, domínio público com certificado do Let's Encrypt e servidor de e-mail real.
- Uma prova interrompida (computador desligado no meio) deixa containers e volumes. A seguinte avisa e mostra como apagar, e nada da prova volta sozinho com o computador.
