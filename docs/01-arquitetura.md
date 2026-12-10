# Arquitetura

## Estilo

Monolito modular em Spring Boot, com serviço de IA separado em Python a partir da fase 3, ligados por fila de eventos a partir da fase 2. Microsserviços completos só se justificam depois, com mais de um time ou carga que exija escalar partes isoladas.

- **Monolito modular:** módulos de elenco, disciplina, médico, calendário e alertas no mesmo deploy, com arquitetura hexagonal.
- **Multi-clube:** coluna `clube_id` em todas as tabelas de negócio e Row-Level Security no PostgreSQL.
- **Orientada a eventos (fase 2):** cada coleta ou fato novo publica um evento.

## Componentes

```
Angular  ->  Spring Boot (regras, segurança, multi-clube)  <->  PostgreSQL
                  |
                  +-> Motor de alertas -> Notificações (painel, e-mail)

Fase 2: Fontes externas -> Ingestão (agendador, conectores, fila)
Fase 3: Serviço de IA (Python, FastAPI) -> grava fatos verificados no PostgreSQL
```

## Tecnologias

| Camada | Tecnologia | Fase |
|---|---|---|
| Backend | Java 21, Spring Boot 3, Spring Security, Spring Data JPA | 1 |
| Frontend | Angular, TypeScript estrito | 1 |
| Banco | PostgreSQL com RLS, Flyway | 1 |
| Cache e deduplicação | Redis (só se necessário) | 2 |
| Fila de eventos | RabbitMQ (ADR 0008) | 2 |
| Serviço de IA | Python, FastAPI | 3 |
| LLM | API de LLM com saída estruturada e chamada de ferramentas | 3 |
| Agendamento | Spring Scheduler (ADR 0008) | 2 |
| Notificações | E-mail e painel (fase 1); push e WhatsApp (depois) | 1 |
| Infra | Docker; Kubernetes quando escalar; CI com GitHub Actions | 1 |

## Princípios

- O domínio não depende de framework. Provedores de dados entram por portas e adaptadores.
- O LLM nunca escreve um número que não esteja no banco com fonte.
- Segurança por padrão: perfil + `clube_id` + RLS. Dado médico com permissão própria e auditoria.
- Decisões de arquitetura viram ADRs curtos em `docs/adr/`.
