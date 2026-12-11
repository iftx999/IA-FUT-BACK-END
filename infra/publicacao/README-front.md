# Gestão de Futebol com IA · front-end

App Angular. O back-end, o serviço de IA e os documentos ficam em
[IA-FUT-BACK-END](https://github.com/iftx999/IA-FUT-BACK-END).

```bash
npm ci
npm start        # http://localhost:4200, com proxy de /api para o back-end na porta 8080
npm run verify   # formatação, lint, testes e build
```

O cliente da API (`src/app/api`) é gerado de `contrato/openapi.json`, cópia do contrato publicado pelo
back-end: `npm run api:gerar`. Testes de ponta a ponta: `npm run e2e`, com o back-end e o serviço de IA no ar
(veja os passos em `.github/workflows/ci.yml`).

O `Dockerfile` gera o site com o nginx. Para pôr o sistema no ar, siga `docs/14-implantacao.md` do IA-FUT-BACK-END.
