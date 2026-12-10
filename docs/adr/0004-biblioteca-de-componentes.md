# ADR 0004 · Angular Material com identidade visual própria

- **Data:** 2026-12-07
- **Status:** aceita

## Contexto

As primeiras telas usavam HTML e CSS simples e ficaram visualmente pobres. O README deixava o template em aberto (ng-matero ou Sakai-NG). Ao testar o PrimeNG 22 (base do Sakai), a tela passou a exibir o selo "Invalid PrimeUI License". Desde a família PrimeUI, o PrimeNG exige chave de licença. A licença gratuita (Community) só vale para organizações com menos de US$ 1 milhão de faturamento e menos de 10 funcionários, o que exclui clubes da Série A e B.

## Opções consideradas

1. PrimeNG com licença comercial: custo por desenvolvedor e dependência de chave.
2. spartan/ui (estilo shadcn, MIT): visual moderno, mas o projeto é mais novo, tem menos componentes prontos e exige Tailwind.
3. Angular Material (MIT): oficial, mantido junto com o Angular, acessível, com tema por variáveis CSS (`--mat-sys-*`).

## Decisão

Opção 3, com identidade visual própria por cima.

- **Tema.** Paleta gerada a partir do verde da marca (`ng generate @angular/material:theme-color`) em `src/app/core/tema/_theme-colors.scss`. Ajustes de forma e tamanho via `mat.*-overrides` em `styles.scss`.
- **Identidade.**
  - Menu lateral escuro cor de gramado e fundo claro esverdeado.
  - Barlow Condensed em títulos e números, Barlow no texto (via `@fontsource`).
  - "Chapa" da posição (GOL, ZAG…) como numeração de camisa.
  - Desenho do campo no login e no menu.
- **Ícones.** SVG embutido (desenhos do Lucide, licença ISC) em `compartilhado/icone.ts`, só os usados. Uma fonte de ícones inteira pesaria vários MB.
- **Cores de status.** Continuam fixas, fora do tema, como manda a regra do front.
- **Tema do clube (T004).** Trocará a paleta primária e o escudo. Não mexe nas cores de status.

## Consequências

- Nenhuma dependência de front com licença comercial.
- Os selects do Material não são `<select>` nativos. Nos testes, o valor é alterado pelo formulário (`formularioDe` em `src/testing`).
- Novos ícones entram no mapa de `icone.ts`.

## Adendo (T004): tema do clube e modo escuro

- O tema do Material é gerado com `theme-type: color-scheme`: as cores usam `light-dark()` e o modo escuro só troca o `color-scheme` da raiz (classe `tema-escuro`).
- As cores do clube sobrescrevem em tempo de execução `--mat-sys-primary`, `--mat-sys-on-primary`, os containers primário e secundário, `--gf-destaque`, `--gf-destaque-claro` e o fundo do menu (`--gf-gramado`, derivado da primária). A identidade "gramado à noite" continua sendo o padrão quando o clube não tem cores.
- `--status-*` e `--cartao-*` ficam fora do tema por regra e por teste.
