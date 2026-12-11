# Modelo de dados

Todas as tabelas de negócio têm `clube_id` (exceto as globais marcadas) e colunas de auditoria (`criado_em`, `atualizado_em`). Chaves primárias em UUID.

## Fase 1

| Grupo | Entidade | Campos principais | Relações |
|---|---|---|---|
| Base | Clube (tenant) | nome, série, cor primária, cor secundária, escudo | Tem usuários, atletas |
| Base | Usuário | nome, e-mail, perfil, senha (hash), situação (convidado, ativo, sem acesso) | Pertence a um clube |
| Base | Time (global) | nome, sigla | Clubes e adversários são times |
| Elenco | Atleta | nome, posição, status, data de nascimento | Tem contrato, cartões, lesões |
| Elenco | Contrato | início, fim | Atleta |
| Jogo | Competição | nome, série, temporada, tipo (pontos corridos ou mata-mata) | Tem rodadas e partidas |
| Jogo | Partida | data, rodada, mandante, visitante, placar, situação | Competição, Times |
| Jogo | Escalação | formação, titulares, reservas | Partida, clube |
| Jogo | Cartão | tipo (amarelo ou vermelho), minuto | Atleta, Partida |
| Saúde | Lesão | tipo, data, previsão de retorno, situação | Atleta; tem tratamentos |
| Saúde | Tratamento | protocolo, início, fim, responsável | Lesão |
| Saúde | AcessoDadoMedico | usuário, atleta, data e hora | Auditoria |
| Alertas | RegraAlerta | tipo, parâmetros, destinatários | Clube |
| Alertas | Notificacao | tipo, prioridade, canal, lida | Usuário, RegraAlerta |
| Alertas | PreferenciaNotificacao | tipo de alerta, canal, horário silencioso | Usuário |

## Fases seguintes (referência, não implementar na fase 1)

EventoPartida, FatoVerificado, RelatorioAdversario.

Já implementadas na fase 2: FonteDados e ColetaBruta (T012, ADR 0008); CargaTreino, MinutagemPartida e Substituicao (T016, `docs/09-carga-de-treino.md`); ConfiguracaoFadiga e RegraFadiga (T017, `docs/10-fadiga.md`); `evento_saida` (caixa de saída dos eventos de integração) e `fadiga_atleta` (último nível de fadiga de cada atleta, para o monitor), da T018 (ADR 0010); `equivalencia_externa` (nome e id na fonte ligados a competição, time, atleta, partida ou cartão do sistema, com a fila de revisão) e `importacao_coleta` (resultado da importação de cada coleta), da T013 (`docs/03-coleta-e-verificacao.md`).

Já implementadas na fase 3: `dossie_adversario` (T024): uma linha por versão do dossiê de uma partida, com o conteúdo em JSONB e o `formato` da estrutura. Nunca é alterada nem apagada; gerar de novo grava a versão seguinte. Estrutura em `docs/04-ia-adversario.md`. `relatorio_adversario` (T025, a RelatorioAdversario do modelo): uma linha por versão do relatório da partida, com o dossiê usado, o conteúdo em JSONB, os fatos citados (`fatos_citados`, com índice GIN) e o modelo e prompt que redigiram. `relatorio_automatico` (T026): execuções do relatório automático, uma linha por relatório inicial (marco 0) e por revisão (marco em minutos), únicas por clube, partida encerrada e marco; guarda o próximo jogo, a situação, as coletas esperadas, o relatório gerado e as tentativas. `regra_relatorio_adversario` (T028): perfis que o gestor liberou para ler o relatório. `escalacao_provavel_vista` (T029): formação e titulares que o monitor viu por último em cada próximo jogo, uma linha por mudança; a escalação provável em si não é gravada. `sugestao_descartada` (T030): sugestões do cruzamento que a comissão descartou em cada partida, com motivo, quem e quando; desfazer só marca a linha, nunca apaga. `whatsapp_consentimento` (T031): autorização de cada usuário, com o telefone cifrado e descartado na saída; a linha fica como histórico. `whatsapp_envio` (T031): fila e registro de entrega de cada mensagem, sem número nem texto. `whatsapp_uso_diario` (T031): mensagens por clube e dia, para o limite. `notificacao.link` (T026): caminho do app que o alerta abre.

Na fase 5: `pedido_do_titular` (T040): pedido do atleta sobre os próprios dados, com prazo gravado no registro. Nunca é apagado, e só a conclusão é preenchida depois. `segundo_fator` e `codigo_de_recuperacao` (T041): verificação em duas etapas, globais porque são lidas no login; segredo cifrado e códigos só como resumo.

## Convenção multi-clube (desde a T003)

Toda tabela de negócio nova segue o modelo abaixo (detalhes e motivos no ADR 0003):

```sql
CREATE TABLE exemplo (
    id            UUID PRIMARY KEY,
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    -- ...
    criado_em     TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_exemplo_clube ON exemplo (clube_id);
SELECT habilitar_isolamento_por_clube('exemplo');
```

Tabelas globais (sem `clube_id`) são exceção e precisam estar justificadas em `CoberturaDeRlsIT`. Hoje: `time_futebol`, `token_renovacao` e `flyway_schema_history`. O `clube` é isolado pela própria coluna `id`.

Nomes físicos: `Time` é a tabela `time_futebol`, porque `time` é palavra reservada de tipo no PostgreSQL.

## Observações

- Atleta.status é derivado das lesões, suspensões e contrato. Valores: APTO, LESIONADO, SUSPENSO, PENDURADO (alerta, ainda apto), EM_RETORNO.
- `Time` é global (sem `clube_id`), base de clubes e adversários; o `Clube` referencia um `Time` (um clube por time). Validado na T006 (ADR 0005): nome único sem acento (`nome_busca`), carga inicial com os 40 times da Série A e B de 2026, criação por GESTOR e COMISSAO_TECNICA e nenhuma edição pela API.
- `Competicao`, `Rodada` e `Partida` são por clube (RLS). Rodada é única por número na competição. Partida: `situacao` AGENDADA, EM_ANDAMENTO, ENCERRADA ou ADIADA; placar só em andamento ou encerrada, obrigatório quando encerrada; mandante diferente do visitante; `encerramento_publicado` garante um único `PartidaEncerrada`. Datas em `TIMESTAMPTZ` (UTC); a tela mostra no horário de Brasília.
- Classificação do campeonato é derivada das partidas, não é tabela própria na fase 1. Só as regras da tabela são gravadas: `regra_classificacao` (ordem dos critérios de desempate por competição) e `zona_classificacao` (faixas de posição com nome e cor).
