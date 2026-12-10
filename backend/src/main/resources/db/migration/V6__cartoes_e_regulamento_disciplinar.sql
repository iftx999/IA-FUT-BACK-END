-- T007: regulamento disciplinar por competição e cartões dos atletas do clube.

-- Valores padrão confirmados pelo produto em 2026-12-07 (3 amarelos, 1 jogo por vermelho, sem zerar
-- por fase). Cada competição pode mudar. Ver docs/08-regras-disciplinares.md.
ALTER TABLE competicao
    ADD COLUMN amarelos_para_suspensao INTEGER NOT NULL DEFAULT 3
        CONSTRAINT ck_competicao_amarelos CHECK (amarelos_para_suspensao BETWEEN 1 AND 20),
    ADD COLUMN jogos_por_vermelho INTEGER NOT NULL DEFAULT 1
        CONSTRAINT ck_competicao_vermelho CHECK (jogos_por_vermelho BETWEEN 0 AND 20),
    -- A partir desta rodada a contagem de amarelos recomeça (ex.: mudança de fase numa copa).
    ADD COLUMN zerar_amarelos_na_rodada INTEGER
        CONSTRAINT ck_competicao_zerar CHECK (zerar_amarelos_na_rodada >= 1);

ALTER TABLE partida ADD CONSTRAINT uq_partida_chave UNIQUE (id, competicao_id, clube_id);

CREATE TABLE cartao (
    id            UUID PRIMARY KEY,
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    partida_id    UUID        NOT NULL,
    competicao_id UUID        NOT NULL,
    atleta_id     UUID        NOT NULL,
    tipo          VARCHAR(10) NOT NULL CHECK (tipo IN ('AMARELO', 'VERMELHO')),
    minuto        INTEGER    CHECK (minuto BETWEEN 0 AND 150),
    criado_em     TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- Partida, competição e atleta sempre do mesmo clube do cartão.
    CONSTRAINT fk_cartao_partida FOREIGN KEY (partida_id, competicao_id, clube_id)
        REFERENCES partida (id, competicao_id, clube_id),
    CONSTRAINT fk_cartao_atleta FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id)
);
CREATE INDEX ix_cartao_clube ON cartao (clube_id);
CREATE INDEX ix_cartao_partida ON cartao (partida_id);
CREATE INDEX ix_cartao_atleta ON cartao (atleta_id);
SELECT habilitar_isolamento_por_clube('cartao');
