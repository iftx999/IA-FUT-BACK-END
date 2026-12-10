# T008 · Lesões e tratamento

- **Fase:** 1
- **Depende de:** T005
- **Status:** em andamento

## Contexto

Lesão e tratamento são dados de saúde, categoria sensível da LGPD. O detalhe clínico só pode ser visto pelo perfil MEDICO. Todos os outros perfis veem apenas o status do atleta.

## Objetivo

Registrar lesões e tratamentos com acesso restrito e auditoria, refletindo o status do atleta.

## Escopo

- Entidades Lesão (tipo, data, previsão de retorno, situação) e Tratamento (protocolo, início, fim, responsável).
- Situações da lesão: ATIVA, EM_RETORNO, LIBERADA.
- Integrar ao serviço único de status do atleta: LESIONADO enquanto ATIVA, EM_RETORNO quando em retorno, APTO quando LIBERADA.
- Permissões:
  - MEDICO: lê e edita todo o detalhe clínico.
  - Demais perfis: veem somente o status do atleta e a previsão de retorno em nível de data, sem diagnóstico.
- Auditoria: toda leitura do detalhe clínico grava usuário, atleta e data e hora em AcessoDadoMedico.
- Os endpoints de detalhe clínico retornam 403 para qualquer perfil que não seja MEDICO.
- Tela do departamento médico: lista de lesionados, detalhe da lesão, registro de tratamento e liberação.
- Dado clínico nunca em log, nunca em cache de navegador e nunca em resposta de endpoint de outro módulo.

## Fora de escopo

- Notificações (T010), prontuário completo, exames, integração com sistemas médicos.

## Critérios de aceite

- [x] MEDICO registra lesão e tratamento e o status do atleta muda para LESIONADO.
- [x] Liberar a lesão volta o atleta para APTO (ou outro status derivado).
- [x] Perfil não MEDICO recebe 403 no detalhe clínico e vê apenas status.
- [x] Cada leitura do detalhe clínico gera registro de auditoria consultável.
- [x] Nenhum campo clínico aparece em logs nem em respostas de outros endpoints (elenco, campo tático, alertas).

## Notas de implementação

- 2026-12-07: módulo `medico` (migração V7: `lesao`, `tratamento`, `acesso_dado_medico` com RLS; a aplicação não tem UPDATE nem DELETE na trilha). Política em `docs/adr/0006-acesso-a-dado-de-saude.md`.
- O elenco recebe só LESIONADO, EM_RETORNO ou DISPONIVEL pela porta `ConsultaMedica`. Os demais perfis veem atleta, status e previsão em `GET /api/v1/indisponibilidades` (no Início, "Precisam de atenção" mostra a previsão).
- Auditoria: lista, histórico do atleta e detalhe gravam um acesso por atleta lido. Consulta em `GET /api/v1/acessos-dado-medico` (MEDICO e GESTOR) e na tela `/departamento-medico/acessos`.
- Telas: `/departamento-medico` (lista em aberto e liberadas, registro de lesão) e `/departamento-medico/lesoes/:id` (situação, dados e tratamentos). O MEDICO cai direto no departamento após o login.
- Premissas registradas na ADR 0006, a validar: precedência do status (LESIONADO, SUSPENSO, EM_RETORNO, PENDURADO, APTO), alta final (recaída é lesão nova) e trilha visível ao GESTOR.
- Testes: `LesaoTest`, `TratamentoTest`, `IndisponibilidadeMedicaTest`, `StatusDoAtletaServicoTest` (precedência), `DepartamentoMedicoIT` (ciclo, 403, auditoria, isolamento, vazamento em respostas e logs, `Cache-Control: no-store`) e matriz de perfis. `./mvnw verify` e `npm run verify` passando.
- Pendente: só a execução no CI (como na T001).

## Testes

- Unitários da transição de situação da lesão.
- Integração: matriz de permissão por perfil, auditoria gravada, isolamento por clube.
- Teste que confirma que o endpoint de elenco não expõe campos clínicos.

## Definição de pronto

Critérios marcados e ADR curto registrando a política de acesso a dado de saúde.
