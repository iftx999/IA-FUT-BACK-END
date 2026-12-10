# ADR 0001 · Versões da stack no setup inicial

- **Data:** 2026-12-07
- **Status:** aceita

## Contexto

O `CLAUDE.md` pedia Spring Boot 3. Na data do setup (T001), a linha 3.x (última 3.5.16) já não tinha suporte open source, encerrado em junho de 2026. A versão estável atual é a 4.2.0, compatível com Java 21. No front, a versão estável atual do Angular é a 22, que usa o Vitest como executor de testes padrão (o Karma está descontinuado).

## Opções consideradas

1. Spring Boot 3.5.16: segue o texto original, mas fica sem correções de segurança open source e força uma migração em breve.
2. Spring Boot 4.2: versão suportada, mesma família de APIs (Spring Security, Data JPA, Flyway) e Java 21.

## Decisão

- Back-end em **Spring Boot 4.2** com Java 21 (escolha do responsável pelo projeto).
- Front-end em **Angular 22** com **Vitest** (padrão do Angular CLI, com API compatível com a do Jest).
- OpenAPI via springdoc 3.x. Formatação Java checada pelo Spotless (palantir-java-format) e compilação com `-Xlint:all -Werror`.
- PostgreSQL 17 no ambiente local e nos testes (Testcontainers). No local, porta 5433, para não colidir com instalações existentes na 5432.

## Consequências

- Exemplos e tutoriais de Spring Boot 3 podem exigir ajuste (por exemplo, pacotes de teste reorganizados por módulo no Boot 4).
- O `CLAUDE.md` passa a citar Spring Boot 4 e Vitest.
