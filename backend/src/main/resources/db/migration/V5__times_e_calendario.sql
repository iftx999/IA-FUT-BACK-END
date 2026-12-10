-- T006: times globais (busca, unicidade e carga inicial) e calendário (competições, rodadas e partidas).

-- Times: nome normalizado (minúsculas, sem acento, espaços simples) para busca e unicidade.
-- A aplicação calcula o valor; aqui só preenchemos as linhas que já existiam.
ALTER TABLE time_futebol ADD COLUMN nome_busca VARCHAR(120);
UPDATE time_futebol
   SET nome_busca = regexp_replace(
           lower(translate(trim(nome),
               'ÁÀÂÃÄáàâãäÉÈÊËéèêëÍÌÎÏíìîïÓÒÔÕÖóòôõöÚÙÛÜúùûüÇçÑñ',
               'AAAAAaaaaaEEEEeeeeIIIIiiiiOOOOOoooooUUUUuuuuCcNn')),
           '\s+', ' ', 'g');
ALTER TABLE time_futebol ALTER COLUMN nome_busca SET NOT NULL;
CREATE UNIQUE INDEX uq_time_nome_busca ON time_futebol (nome_busca);

-- Carga inicial: os 40 clubes das Séries A e B de 2026 (fontes: CBF e imprensa esportiva,
-- conferidas em dezembro de 2026). O time não guarda série; quem tem série é o Clube.
-- Siglas no padrão usual de placares. Nome já existente é ignorado.
INSERT INTO time_futebol (id, nome, sigla, nome_busca)
SELECT gen_random_uuid(), nome, sigla, nome_busca
  FROM (VALUES
    ('Athletico-PR', 'CAP', 'athletico-pr'),
    ('Atlético-MG', 'CAM', 'atletico-mg'),
    ('Bahia', 'BAH', 'bahia'),
    ('Botafogo', 'BOT', 'botafogo'),
    ('Chapecoense', 'CHA', 'chapecoense'),
    ('Corinthians', 'COR', 'corinthians'),
    ('Coritiba', 'CFC', 'coritiba'),
    ('Cruzeiro', 'CRU', 'cruzeiro'),
    ('Flamengo', 'FLA', 'flamengo'),
    ('Fluminense', 'FLU', 'fluminense'),
    ('Grêmio', 'GRE', 'gremio'),
    ('Internacional', 'INT', 'internacional'),
    ('Mirassol', 'MIR', 'mirassol'),
    ('Palmeiras', 'PAL', 'palmeiras'),
    ('Red Bull Bragantino', 'RBB', 'red bull bragantino'),
    ('Remo', 'REM', 'remo'),
    ('Santos', 'SAN', 'santos'),
    ('São Paulo', 'SAO', 'sao paulo'),
    ('Vasco da Gama', 'VAS', 'vasco da gama'),
    ('Vitória', 'VIT', 'vitoria'),
    ('América-MG', 'AME', 'america-mg'),
    ('Athletic', 'ATH', 'athletic'),
    ('Atlético-GO', 'ACG', 'atletico-go'),
    ('Avaí', 'AVA', 'avai'),
    ('Botafogo-SP', 'BFS', 'botafogo-sp'),
    ('Ceará', 'CEA', 'ceara'),
    ('CRB', 'CRB', 'crb'),
    ('Criciúma', 'CRI', 'criciuma'),
    ('Cuiabá', 'CUI', 'cuiaba'),
    ('Fortaleza', 'FOR', 'fortaleza'),
    ('Goiás', 'GOI', 'goias'),
    ('Juventude', 'JUV', 'juventude'),
    ('Londrina', 'LON', 'londrina'),
    ('Náutico', 'NAU', 'nautico'),
    ('Novorizontino', 'NOV', 'novorizontino'),
    ('Operário-PR', 'OPE', 'operario-pr'),
    ('Ponte Preta', 'PON', 'ponte preta'),
    ('São Bernardo', 'SBE', 'sao bernardo'),
    ('Sport', 'SPT', 'sport'),
    ('Vila Nova', 'VIL', 'vila nova')
  ) AS carga (nome, sigla, nome_busca)
ON CONFLICT (nome_busca) DO NOTHING;

-- Competição do clube (ex.: "Brasileirão Série A 2027"). Série só para competições com série.
CREATE TABLE competicao (
    id            UUID PRIMARY KEY,
    clube_id      UUID         NOT NULL REFERENCES clube (id),
    nome          VARCHAR(120) NOT NULL,
    nome_busca    VARCHAR(120) NOT NULL,
    serie         VARCHAR(1)   CHECK (serie IN ('A', 'B')),
    temporada     INTEGER      NOT NULL CHECK (temporada BETWEEN 1900 AND 2100),
    tipo          VARCHAR(20)  NOT NULL CHECK (tipo IN ('PONTOS_CORRIDOS', 'MATA_MATA')),
    criado_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_competicao_id_clube UNIQUE (id, clube_id),
    CONSTRAINT uq_competicao_nome_temporada UNIQUE (clube_id, nome_busca, temporada)
);
CREATE INDEX ix_competicao_clube ON competicao (clube_id, temporada);
SELECT habilitar_isolamento_por_clube('competicao');

-- Rodada (pontos corridos) ou fase (mata-mata), numerada dentro da competição.
CREATE TABLE rodada (
    id            UUID PRIMARY KEY,
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    competicao_id UUID        NOT NULL,
    numero        INTEGER     NOT NULL CHECK (numero >= 1),
    descricao     VARCHAR(60),
    criado_em     TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_rodada_numero UNIQUE (competicao_id, numero),
    CONSTRAINT uq_rodada_chave UNIQUE (id, competicao_id, clube_id),
    CONSTRAINT fk_rodada_competicao FOREIGN KEY (competicao_id, clube_id) REFERENCES competicao (id, clube_id)
);
CREATE INDEX ix_rodada_clube ON rodada (clube_id);
SELECT habilitar_isolamento_por_clube('rodada');

-- Partida. Mandante e visitante são times globais; podem ser jogos de outros clubes da competição
-- (a classificação da T011 é derivada das partidas).
CREATE TABLE partida (
    id                     UUID PRIMARY KEY,
    clube_id               UUID        NOT NULL REFERENCES clube (id),
    competicao_id          UUID        NOT NULL,
    rodada_id              UUID        NOT NULL,
    data_hora              TIMESTAMPTZ NOT NULL,
    mandante_id            UUID        NOT NULL REFERENCES time_futebol (id),
    visitante_id           UUID        NOT NULL REFERENCES time_futebol (id),
    situacao               VARCHAR(20) NOT NULL CHECK (situacao IN ('AGENDADA', 'EM_ANDAMENTO', 'ENCERRADA', 'ADIADA')),
    gols_mandante          INTEGER     CHECK (gols_mandante >= 0),
    gols_visitante         INTEGER     CHECK (gols_visitante >= 0),
    -- Garante que PartidaEncerrada é publicada uma única vez, mesmo se a partida for reaberta.
    encerramento_publicado BOOLEAN     NOT NULL DEFAULT FALSE,
    criado_em              TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizado_em          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_partida_times_distintos CHECK (mandante_id <> visitante_id),
    CONSTRAINT ck_partida_placar_completo CHECK ((gols_mandante IS NULL) = (gols_visitante IS NULL)),
    CONSTRAINT ck_partida_encerrada_com_placar CHECK (situacao <> 'ENCERRADA' OR gols_mandante IS NOT NULL),
    CONSTRAINT fk_partida_competicao FOREIGN KEY (competicao_id, clube_id) REFERENCES competicao (id, clube_id),
    CONSTRAINT fk_partida_rodada FOREIGN KEY (rodada_id, competicao_id, clube_id)
        REFERENCES rodada (id, competicao_id, clube_id)
);
CREATE INDEX ix_partida_clube_data ON partida (clube_id, data_hora);
CREATE INDEX ix_partida_competicao ON partida (competicao_id, data_hora);
CREATE INDEX ix_partida_mandante ON partida (mandante_id);
CREATE INDEX ix_partida_visitante ON partida (visitante_id);
SELECT habilitar_isolamento_por_clube('partida');
