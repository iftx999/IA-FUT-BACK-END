# Visão

Plataforma para clubes da Série A e B do Brasileirão que une a gestão interna do elenco com uma IA que coleta, verifica e analisa informações do próximo adversário. O gestor escolhe o clube, e o sistema passa a controlar elenco, tática, carga, cartões, lesões e tratamento em um só lugar.

## Perfis

| Perfil | Acessa | Recebe alertas de |
|---|---|---|
| GESTOR | Visão geral, calendário, relatórios | Todos os críticos |
| COMISSAO_TECNICA | Tática, escalação, relatório do adversário | Cartões, escalação, suspensões |
| PREPARACAO_FISICA | Carga, minutos, calendário | Fadiga |
| MEDICO | Lesões, tratamento, liberação | Lesão e retorno |
| ANALISTA | Coleta, fontes, validação de dados | Falhas de coleta, conflitos de fonte |

Dados médicos ficam restritos ao perfil MEDICO. Os demais perfis veem apenas o status do atleta (apto ou indisponível).

## Módulos

| Módulo | O que faz |
|---|---|
| Elenco | Cadastro de atletas, posição, contrato e status |
| Tática | Formações, escalação por jogo, campo tático |
| Carga e performance | Minutos jogados, carga de treino, intervalo entre jogos (fase 2) |
| Disciplina | Amarelos e vermelhos, pendurados e suspensões |
| Departamento médico | Lesões, diagnóstico, tratamento e previsão de retorno |
| Calendário | Jogos, treinos, viagens, tabela do campeonato |
| Adversário (IA) | Coleta, verificação e relatório do próximo confronto (fase 3) |

## Campo tático

Tela principal do módulo Tática. Mostra os 11 titulares e os reservas em campo. Cada atleta é um círculo: o anel indica a fadiga (baixa, média, alta tracejada) e o selo amarelo indica os cartões acumulados (2 = pendurado). Permite trocar de formação, arrastar atletas do banco para o campo e avisa ao escalar atleta pendurado, lesionado, suspenso ou com fadiga alta.

## Tema do clube

A interface assume cor primária, cor secundária e escudo do clube. As cores de status (fadiga, cartões e alertas) são fixas. O gramado do campo tático é neutro.

## Fora de escopo da Fase 1

- Coleta automática de dados externos e qualquer uso de LLM.
- Fadiga calculada (na fase 1 o anel de fadiga aparece como "não calculado").
- Fila de eventos, WhatsApp e integração com GPS.

## Riscos principais

- Qualidade, cobertura e licença dos dados externos (fases 2 e 3).
- LGPD: lesão e tratamento são dados de saúde, categoria sensível.
- Escudos são marca registrada: usar só o do próprio clube.
