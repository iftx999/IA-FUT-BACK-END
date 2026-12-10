# T020 · Catálogo de fontes configurável

- **Fase:** 3
- **Depende de:** gate da fase 2 (cada dado com fonte e nível de confiança), T019
- **Status:** concluída (falta o CI verde)

## Contexto

O clube deve poder escolher de onde a IA busca informação: fontes oficiais, APIs, estatística aberta, imprensa ou fontes que ele mesmo indicar. Ver `docs/03-coleta-e-verificacao.md`.

## Objetivo

Catálogo de fontes por clube, editável pelo usuário, com peso de confiança e modo de uso.

## Escopo

- Tipos de fonte: OFICIAL, API_ESPORTIVA, ESTATISTICA_ABERTA, IMPRENSA, DEFINIDA_PELO_CLUBE.
- Confiança padrão por tipo (alta, média, baixa), com **peso editável por fonte**.
- Modo de uso por fonte: SO_ALERTAR ou PODE_ALIMENTAR_RELATORIO.
- Tela para ativar, desativar, adicionar (URL, RSS ou perfil oficial) e ajustar fontes do clube.
- Quem pode adicionar fonte nova é **decisão em aberto** (qualquer usuário ou só o GESTOR). Implementar como configuração do clube, padrão: só GESTOR e ANALISTA.
- Ao adicionar fonte: validar a URL, checar se é RSS ou API suportada e avisar sobre termos de uso (o sistema não faz scraping de página que o clube não tenha direito de coletar). Registrar quem adicionou.
- Fontes de imprensa entram com modo SO_ALERTAR por padrão.

## Fora de escopo

- Extração de texto (T022), verificação cruzada (T023).

## Critérios de aceite

- [x] O clube ativa, desativa e adiciona fontes sem mudança de código.
- [x] Peso de confiança e modo de uso alteram o comportamento da verificação futura (guardados e expostos).
- [x] URL inválida ou não suportada é recusada com mensagem clara.
- [x] Fonte de imprensa nasce como SO_ALERTAR.
- [x] Permissão de adicionar fonte respeita a configuração do clube.
- [x] Cada clube vê só o seu catálogo.

## Testes

- Unitários das regras de peso e modo.
- Integração: CRUD de fontes, permissões e isolamento por clube.

## Definição de pronto

Critérios marcados e decisão sobre quem adiciona fontes registrada em ADR.

## Notas de implementação

- A decisão de quem adiciona fontes está na ADR 0012: regra por clube, padrão `GESTOR_E_ANALISTA`, alterada pelo GESTOR na tela.
- Os pesos padrão por tipo (`gf.fontes.peso-padrao`) são premissa em aberto. O peso e o modo ficam guardados e expostos para a verificação da T023.
- O modo `PODE_ALIMENTAR_RELATORIO` da especificação é o `ALIMENTA_RELATORIO` que já existia.
- Conector novo: `rss` (RSS e Atom). Perfil oficial em rede social fica para quando houver um conector por API, porque o sistema não faz scraping.
- A URL é conferida pelo conector antes de gravar. Há proteção contra endereço interno: veja `docs/03-coleta-e-verificacao.md`, seção "Catálogo de fontes".
- Testes:
  - Unitários: `PoliticaDoCatalogoTest`, `EnderecoDeFonteTest`, `ConectorRssTest`.
  - Integração: `CatalogoDeFontesIT`, com a matriz de perfis atualizada.
  - Front: `catalogo-de-fontes.spec.ts`.
