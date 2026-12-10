-- T017: regras de fadiga por clube. Sem linha em configuracao_fadiga, vale a sugestão do sistema
-- (gf.fadiga.sugestao), marcada na tela como "a validar com a preparação física".

CREATE TABLE configuracao_fadiga (
    clube_id       UUID        PRIMARY KEY REFERENCES clube (id),
    atualizada_por UUID        NOT NULL REFERENCES usuario (id),
    atualizada_em  TIMESTAMPTZ NOT NULL DEFAULT now()
);
SELECT habilitar_isolamento_por_clube('configuracao_fadiga');

CREATE TABLE regra_fadiga (
    id          UUID          PRIMARY KEY,
    clube_id    UUID          NOT NULL REFERENCES configuracao_fadiga (clube_id) ON DELETE CASCADE,
    ordem       INTEGER       NOT NULL CHECK (ordem >= 0),
    tipo        TEXT          NOT NULL CHECK (tipo IN ('MINUTOS_JOGADOS', 'JOGOS_NA_JANELA', 'INTERVALO_CURTO', 'CARGA_DE_TREINO')),
    janela_dias INTEGER       CHECK (janela_dias BETWEEN 1 AND 56),
    limite      NUMERIC(9, 2) CHECK (limite > 0),
    nivel       TEXT          NOT NULL CHECK (nivel IN ('MEDIA', 'ALTA')),
    ativa       BOOLEAN       NOT NULL,
    CHECK (NOT ativa OR limite IS NOT NULL),
    UNIQUE (clube_id, ordem)
);
CREATE INDEX ix_regra_fadiga_clube ON regra_fadiga (clube_id);
SELECT habilitar_isolamento_por_clube('regra_fadiga');
