# 10 · Fadiga por regras

Implementado na T017, com a decisão registrada no ADR 0009. A fadiga usa os dados da carga e dos minutos (`docs/09-carga-de-treino.md`).

O código fica em dois lugares:

- **Back-end:** módulo `fadiga`. O motor é `MotorDeFadiga`.
- **Front-end:** pasta `frontend/src/app/features/fadiga`.

## Níveis

| Nível | Quando | Onde aparece |
|---|---|---|
| Alta | Alguma regra de nível alta disparou | Anel vermelho **tracejado** no campo, aviso ao escalar e selo na tela de carga |
| Média | A maior regra disparada é média | Anel âmbar grosso e selo na tela de carga |
| Baixa | Nenhuma regra disparou e há dado suficiente | Anel verde fino |
| Não calculada | Ver abaixo | Anel apagado |

Todo nível traz o motivo em texto. Em média e alta, o motivo são as regras daquele nível que dispararam, uma por fator e janela. Exemplos:

- "3 jogos em 7 dias (limite: 3)";
- "intervalo de 2 dias desde o último jogo (mínimo: 3 dias)";
- "Abaixo dos limites: …".

O motivo aparece no aviso do campo, ao passar o mouse sobre o atleta, no selo da tela de carga e no painel "Fadiga hoje" da página do atleta.

A fadiga fica **não calculada** nestes casos:

- não há regra ativa;
- o atleta não tem treino nem jogo no alcance das regras;
- nenhuma regra disparou, mas falta dado para afirmar que a fadiga é baixa. Isso acontece quando há partida encerrada sem escalação salva na janela ou quando o clube não lançou nenhuma carga na janela da regra de carga.

Se uma regra dispara mesmo com dado faltando, o nível aparece, mas a falta vira uma **pendência**: o nível pode estar subestimado.

## Regras

Cada regra tem fator, janela em dias (contada até a data avaliada), limite, nível (média ou alta) e se está ativa.

| Fator | Indicador | Dispara quando |
|---|---|---|
| Minutos jogados | soma dos minutos na janela | ≥ limite |
| Jogos na janela | jogos com minuto em campo | ≥ limite |
| Intervalo curto | dias desde o último jogo até a data avaliada (sem janela) | < mínimo |
| Carga de treino | soma da carga na janela, na unidade do clube | ≥ limite |

Jogos contam só partidas encerradas com escalação salva. Os minutos saem da escalação, das substituições e das expulsões.

Os limites aceitos são:

- janela de 1 a 56 dias;
- até 20 regras por clube;
- duas regras iguais (mesmo fator, janela e limite) são recusadas.

## Sugestão inicial

Enquanto o clube não salvar regras próprias, vale `gf.fadiga.sugestao` (`application.yml`). Essa sugestão **ainda não foi validada pela preparação física**, e as telas avisam isso. Os valores e de onde vieram estão no ADR 0009.

## API

| Endpoint | Perfis |
|---|---|
| `GET /api/v1/fadiga?data=aaaa-mm-dd` (padrão: hoje) | todos (não é dado clínico) |
| `GET /api/v1/fadiga/regras` | GESTOR, PREPARACAO_FISICA, COMISSAO_TECNICA |
| `PUT /api/v1/fadiga/regras` (substitui todas, na ordem) | GESTOR, PREPARACAO_FISICA |

A data avaliada fica a no máximo `gf.fadiga.distancia-maxima-dias` (366) de hoje.

## Telas

- **Regras de fadiga (`/carga/fadiga`)**:
  - mostra cada regra com a frase do que ela faz e a contagem do elenco por nível hoje;
  - a preparação física e o gestor editam; a comissão técnica só lê;
  - o botão "Restaurar sugestão" volta à sugestão do sistema.
- **Campo tático**: o anel de cada atleta usa a fadiga na data do jogo (jogo encerrado usa a de hoje). Ao escalar um atleta com fadiga alta, o aviso mostra o motivo.
- **Carga e minutos**: há um selo de fadiga média ou alta ao lado do nome. A página do atleta tem o painel "Fadiga hoje".

## Alerta de fadiga (T018)

O nível continua calculado na consulta. Para saber quando ele muda, o `MonitorDeFadiga` reavalia o elenco na data de hoje e compara cada atleta com o último nível conhecido, gravado em `fadiga_atleta`. Só uma mudança de nível publica o evento `fadiga.nivel-alterado`.

O monitor roda:

- depois de cada lançamento de carga ou de minutos;
- quando as regras mudam;
- a cada `gf.fadiga.monitor.intervalo` (1 h), porque a janela anda com o tempo.

O alerta vai para a preparação física e a comissão técnica quando o atleta sobe e chega a `gf.alertas.fadiga.nivel-minimo` (alta, por padrão). A mensagem é o motivo das regras, por exemplo "270 min jogados em 7 dias (limite: 270); 3 jogos em 7 dias (limite: 3)". Quem continua em alta não é avisado de novo; se descer e voltar a subir, recebe outro alerta. Detalhes em `docs/05-notificacoes.md` e na ADR 0010.
