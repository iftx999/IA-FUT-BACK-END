# T004 · Tema do clube

- **Fase:** 1
- **Depende de:** T003
- **Status:** em andamento (falta o CI verde)

## Contexto

A interface assume as cores e o escudo do clube. As cores de status (fadiga, cartões, alertas) continuam fixas, para um clube vermelho ou amarelo não confundir a leitura.

## Objetivo

Tema por clube carregado após o login, com contraste garantido.

## Escopo

- Cadastro do clube ganha: cor primária, cor secundária e escudo (upload de imagem com limite de tamanho e tipo).
- Geração da escala de tons (claro a escuro) a partir da cor primária e escolha automática da cor do texto sobre ela.
- Verificação de contraste WCAG AA. Se a cor deixar o texto ilegível, ajustar o tom e avisar o administrador na tela de configuração.
- Variáveis CSS na raiz da página (`--clube-primaria`, `--clube-secundaria` e derivadas) lidas pelo tema do componente de UI escolhido.
- Variáveis de status separadas (`--status-bom`, `--status-atencao`, `--status-critico`, `--cartao-amarelo`) que o tema do clube nunca sobrescreve.
- Modo claro e escuro com as cores do clube adaptadas.
- Pré-visualização na tela de configuração antes de salvar.
- Tema carregado após o login conforme o clube do usuário.

## Fora de escopo

- Escudos de clubes adversários. Para adversários, mostrar nome e iniciais em círculo neutro.

## Critérios de aceite

- [x] Trocar as cores do clube muda cabeçalho, menu e botões sem recompilar o front.
- [x] Cores de status permanecem iguais para qualquer clube.
- [x] Combinação com contraste insuficiente é ajustada e o administrador é avisado.
- [x] Dois clubes diferentes veem cada um o seu tema.
- [x] Upload recusa arquivo de tipo ou tamanho inválido.

## Testes

- Unitários da geração de tons e da checagem de contraste, com cores problemáticas (amarelo claro, branco, preto).
- Front: teste que o tema é aplicado e que as variáveis de status não mudam.

## Definição de pronto

Critérios marcados e telas verificadas em modo claro e escuro.

## Notas da implementação

- Back-end: colunas `cor_primaria`/`cor_secundaria` em `clube` e tabela `clube_escudo` (BYTEA, RLS) na V11. Endpoints `PUT /clube/cores`, `GET|PUT|DELETE /clube/escudo` (edição só GESTOR; leitura para todos os perfis do clube).
- Escudo: PNG, JPEG ou WebP, conferido pela assinatura do arquivo (o tipo declarado não vale). SVG recusado (pode carregar script). Limite em `gf.clube.escudo.tamanho-maximo` (padrão **512 KB**, decisão em aberto). Upload multipart limitado a 2 MB no Spring.
- Cálculo das cores no front (`core/tema/cores.ts`): escala 50–900, texto automático (branco ou tinta), contraste mínimo **4,5:1 (WCAG AA)**. Se a primária não alcança 4,5:1 sobre o fundo, o app usa um tom ajustado e a tela do clube avisa; o mesmo para a secundária sobre o menu.
- `TemaDoClube` escreve as variáveis na raiz após carregar o clube e as remove ao sair; `--status-*` e `--cartao-*` nunca são escritas (teste em `tema-do-clube.spec.ts` e `cores.spec.ts`).
- Modo claro/escuro (`ModoDeCor`): claro, escuro ou igual ao sistema, botão no rodapé do menu, preferência no `localStorage` (só preferência visual). Cores do clube usam `light-dark()`.
- Cores claras fixas das telas viraram variáveis (`--gf-superficie-suave`, `--gf-trilho`, `--gf-borda-suave`, `--gf-tinta-fraca`).
- Escudo dos adversários segue com sigla (fora de escopo).
- Testes: `EscudoECoresTest`, `ClubeTemaIT`, matriz de perfis; front `cores.spec.ts`, `tema-do-clube.spec.ts`, `clube.spec.ts`.
