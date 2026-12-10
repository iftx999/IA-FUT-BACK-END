# T038 · Cadastro de clube novo

- **Fase:** 5
- **Depende de:** T003, T037
- **Status:** concluída (falta o CI verde)

## Contexto

Clube só nasce no seed de desenvolvimento. Não há como pôr o primeiro clube real no ar.

## Objetivo

Quem opera a plataforma cria um clube e convida o primeiro gestor com um comando, sem abrir nada na internet.

## Escopo

- Comando da própria aplicação: time do cadastro (ou time novo), nome do clube, série, nome e e-mail do gestor.
- Cria tudo ou nada. O convite do gestor sai por e-mail e o link também aparece no terminal, para o caso de ainda não haver servidor de e-mail.
- Recusa com mensagem clara: time não encontrado (com sugestões), time que já tem clube, e-mail já usado.

## Fora de escopo

- Autoatendimento, cobrança, painel da plataforma, exclusão de clube.

## Critérios de aceite

- [x] O comando cria o clube e o gestor consegue entrar pelo convite.
- [x] Falha não deixa clube pela metade.
- [x] Não existe endpoint que crie clube.
- [x] O comando não executa coletas, alertas nem outras rotinas.

## Testes

- Integração: criação, recusas e tudo ou nada.
- Execução real do comando contra um banco descartável.

## Definição de pronto

Critérios marcados e comando documentado.

## Notas da execução

- `java -jar backend.jar criar-clube ...`, em `docs/13-usuarios-e-clubes.md`. Executado de verdade contra um banco descartável.
- A aplicação sobe sem servidor web, sem rotinas agendadas e sem consumir filas (`ComandoDeTerminalIT`); não precisa do RabbitMQ no ar.
