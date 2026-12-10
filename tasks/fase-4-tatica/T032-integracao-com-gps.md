# T032 · Integração com GPS e carga

- **Fase:** 4
- **Depende de:** T016, T017
- **Status:** pendente

## Contexto

Clubes usam sistemas de monitoramento (GPS e frequência cardíaca) que medem a carga real de treino e jogo. Na fase 2 a carga era lançada à mão ou por CSV. Fabricantes e formatos variam, e o clube precisa ter contrato e acesso ao dado.

## Objetivo

Importar carga de treino e jogo diretamente do sistema de monitoramento do clube, atrás de uma porta.

## Escopo

- **Antes de codar:** descobrir com o clube qual sistema usa, que formato de exportação ou API existe e as condições de acesso. Registrar em ADR. Se o clube não tiver sistema, manter o CSV da T016.
- Porta de importador de carga no domínio, com um adaptador por fabricante. Começar por **um** formato real, validado com dados do clube.
- Mapeamento de atleta externo para o Atleta do sistema, com a mesma lógica de reconciliação da T013 e fila de revisão do ANALISTA.
- Métricas importadas: o que o sistema entregar (distância, intensidade, carga). Normalizar para o campo de carga já usado pela fadiga e guardar o valor original.
- A fadiga (T017) passa a usar a carga importada, com o motivo mostrando a origem do dado.
- Dado de saúde fisiológica (frequência cardíaca individual) é sensível: acesso só PREPARACAO_FISICA e GESTOR, com consentimento do atleta e auditoria. Nada disso vai para o LLM.
- Falhas e dados inconsistentes aparecem no painel do analista (T019).

## Fora de escopo

- Vários fabricantes ao mesmo tempo, análise biomecânica, modelo preditivo de lesão.

## Critérios de aceite

- [ ] Um arquivo ou API real do sistema do clube é importado e gera carga por atleta.
- [ ] Atleta não reconhecido vai para a revisão, não é ligado por palpite.
- [ ] A fadiga usa a carga importada e o motivo cita a origem.
- [ ] Dados fisiológicos individuais só aparecem para os perfis autorizados e com auditoria.
- [ ] Reimportar o mesmo arquivo não duplica carga.

## Testes

- Unitários do adaptador com arquivos reais anonimizados.
- Integração: importação, reconciliação, fadiga atualizada e permissões.

## Definição de pronto

Critérios marcados e ADR do fabricante e das condições de acesso registrado.
