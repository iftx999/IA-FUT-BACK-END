# ADR 0006 · Política de acesso a dado de saúde

- **Data:** 2026-12-07
- **Status:** aceita (as escolhas marcadas como "premissa" estão abertas para validação do produto e do jurídico do clube)

## Contexto

Lesão e tratamento são dados de saúde, categoria sensível da LGPD (art. 11). A T008 exige que só o perfil MEDICO veja o detalhe clínico, que os demais vejam apenas o status e a previsão de retorno, e que toda leitura do detalhe fique registrada. O status do atleta (T005) precisa refletir a lesão sem que o dado clínico saia do módulo.

## Opções consideradas

1. Um campo de "lesão" no próprio atleta, filtrado por perfil na resposta: simples, mas o dado clínico passa por todo o código do elenco e qualquer endpoint novo pode vazá-lo.
2. Módulo `medico` separado, que entrega aos outros módulos só uma condição resumida por porta, com o detalhe acessível apenas pelos próprios endpoints: mais código, mas a fronteira do dado fica num lugar só.

## Decisão

Opção 2.

- **Fronteira:** tipo da lesão e tratamentos só existem no módulo `medico`. O elenco recebe, pela porta `ConsultaMedica`, apenas `LESIONADO`, `EM_RETORNO` ou `DISPONIVEL`. Os demais perfis consultam `GET /api/v1/indisponibilidades`, que traz atleta, status e previsão de retorno (data), nunca o tipo.
- **Autorização:** endpoints de lesão e tratamento exigem MEDICO no controller e de novo no serviço (`@PreAuthorize` nos dois). Outros perfis recebem 403 antes de qualquer leitura.
- **Auditoria:** toda leitura do detalhe (lista, histórico do atleta, detalhe da lesão) grava um `AcessoDadoMedico` (usuário, atleta, instante) por atleta lido, na mesma transação da leitura. Escritas não entram na trilha; leitura negada também não, porque nada foi lido. A tabela não tem conteúdo clínico e o papel da aplicação não tem UPDATE nem DELETE nela.
- **Quem consulta a trilha:** MEDICO e GESTOR (premissa: o gestor responde pelo clube e precisa verificar o acesso, e a trilha não revela o diagnóstico).
- **Sem vazamento:** respostas clínicas saem com `Cache-Control: no-store`; o front guarda o dado só em memória (signals do componente), nunca em `localStorage`, `sessionStorage` ou cookies; mensagens de erro do domínio não repetem o texto clínico; nada do módulo vai para log. O teste `DepartamentoMedicoIT` procura um diagnóstico marcado nas respostas de outros endpoints e na saída de log.

## Regras de domínio adotadas

- Situações: ATIVA → EM_RETORNO ou LIBERADA; EM_RETORNO → ATIVA (piora) ou LIBERADA. LIBERADA (alta) é final: recaída é uma lesão nova, para o histórico ficar fiel. A alta grava a data do dia.
- Um atleta pode ter mais de uma lesão em aberto. ATIVA prevalece sobre EM_RETORNO; a previsão exibida é a mais tardia, e fica em branco se alguma lesão ainda não tem previsão.
- **Precedência do status** (premissa: mostra o impedimento mais forte): LESIONADO, SUSPENSO, EM_RETORNO, PENDURADO, APTO. Um atleta em retorno e suspenso aparece como SUSPENSO, porque não joga a próxima partida.
- Lesão só para atleta ativo; data da lesão não pode estar no futuro; tratamento não começa antes da lesão.

## Consequências

- Todo módulo novo que precise saber de saúde (campo tático, alertas, IA) usa a porta resumida ou a lista de indisponíveis. Nunca o repositório de lesões.
- Notificações de lesão (T010) só podem dizer "atleta indisponível", sem diagnóstico.
- O dado de saúde fica no mesmo banco, protegido por RLS e por perfil. Criptografia por coluna e política de retenção ficam para a definição com o jurídico antes de produção (`docs/06-seguranca-e-lgpd.md`).
