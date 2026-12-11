# Decisões de arquitetura (ADR)

Cada decisão de arquitetura vira um arquivo curto nesta pasta, numerado em ordem (`0001-...`, `0002-...`). Use `0000-modelo-de-adr.md` como base.

## ADRs esperados

| Quando | Tema |
|---|---|
| T003 | Estratégia de isolamento multi-clube (RLS) (feito: ADR 0003) |
| T006 | Desenho de Time global e Clube (feito: ADR 0005) |
| T008 | Política de acesso a dado de saúde (feito: ADR 0006) |
| T010 | Troca do motor de alertas síncrono por eventos (feito: ADR 0007) |
| T012 | Kafka ou RabbitMQ (feito: ADR 0008, RabbitMQ) |
| T013 | Fonte de dados inicial (cobertura, custo, licença) (proposto: ADR 0011, falta a decisão do responsável) |
| T017 | Limites padrão de fadiga, validados com a preparação física (proposto: ADR 0009, falta a revisão) |
| T018 | Deduplicação de alertas (Redis ou banco) (feito: ADR 0010, banco) |
| T020 | Quem pode adicionar fontes ao catálogo (proposto: ADR 0012, regra por clube, padrão GESTOR e ANALISTA) |
| T021 | Modelo de LLM (proposto: ADR 0013, padrão Claude Opus 5.5 até a comparação no golden set) |
| T025 | Selos e validação do relatório (proposto: ADR 0014) |
| T027 | Provedor de eventos de bola parada |
| T031 | Provedor de WhatsApp e custos (proposto: ADR 0016, API oficial da Meta; falta contratar) |
| T032 | Sistema de GPS do clube |
| T037 | Convite, recuperação de senha e limite de tentativas (proposto: ADR 0017) |
| T039 | Implantação em um servidor (proposto: ADR 0018; falta escolher o servidor) |
| T041 | Verificação em duas etapas (proposto: ADR 0019; falta decidir os perfis obrigados) |

Os ADRs são criados quando a decisão é tomada, não antes.
