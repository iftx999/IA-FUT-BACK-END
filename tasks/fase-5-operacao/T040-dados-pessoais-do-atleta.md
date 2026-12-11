# T040 · Dados pessoais do atleta

- **Fase:** 5
- **Depende de:** T005, T008, T037
- **Status:** concluída

## Contexto

`docs/06-seguranca-e-lgpd.md` diz que o atleta pode pedir acesso e correção dos próprios dados. Hoje os dados dele estão espalhados por várias telas e nada registra o pedido nem o prazo. Um clube real precisa disso antes de usar o sistema.

## Objetivo

O clube recebe o pedido do atleta, entrega uma cópia de tudo o que guarda sobre ele e registra a resposta no prazo.

## Escopo

- **Cópia dos dados:** uma página por atleta, pronta para imprimir ou salvar em PDF, com cada grupo de dados e para que serve.
- **Parte clínica separada:** só o MEDICO abre, com registro na trilha de acesso. O GESTOR vê o resto.
- **Nada fica de fora calado:** teste que falha quando uma tabela nova com dado de atleta não entra na cópia nem tem motivo registrado para ficar fora.
- **Pedidos:** tipo (acesso ou correção), data em que chegou, prazo, resposta e quem registrou e concluiu. Os vencidos aparecem em destaque.

## Fora de escopo

- Exclusão, anonimização e prazo de guarda: dependem do jurídico. Login do atleta. Dados dos usuários do sistema. Consentimento do atleta (texto com o jurídico).

## Critérios de aceite

- [x] O gestor abre a cópia de um atleta com todos os dados não clínicos e sem nada clínico.
- [x] O médico abre a parte clínica, e a leitura entra na trilha.
- [x] Outros perfis não acessam nenhuma das duas nem os pedidos.
- [x] O pedido nasce com prazo configurável, aparece vencido depois dele e guarda a resposta.
- [x] Pedido concluído não muda mais.
- [x] Um clube não vê pedido nem cópia de atleta de outro.
- [x] A cópia imprime limpa, sem menu nem botões.

## Testes

- Unitários: prazo, vencimento e conclusão do pedido.
- Integração: critérios acima, cobertura das tabelas e matriz de perfis.
- Tela: cópia, pedidos e conclusão.

## Definição de pronto

Critérios marcados, contrato OpenAPI atualizado, telas verificadas em celular e computador, documentação ajustada.

## Notas

- Guia de uso e pendências com o jurídico: `docs/15-dados-pessoais.md`.
- Prazo padrão de 15 dias (`PRIVACIDADE_PRAZO_DO_PEDIDO_DIAS`), hipótese a confirmar com o jurídico.
- O médico consulta os pedidos, mas não registra nem conclui.
- A cópia do gestor inclui quem leu o prontuário e quando, sem o conteúdo clínico.
- Ponta a ponta: `frontend/e2e/dados-pessoais.spec.ts`, em computador e celular.
