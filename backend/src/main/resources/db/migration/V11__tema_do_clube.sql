-- T004: cores e escudo do clube. Sem cor, o app usa a identidade padrão.

ALTER TABLE clube
    ADD COLUMN cor_primaria   VARCHAR(7) CHECK (cor_primaria ~ '^#[0-9A-F]{6}$'),
    ADD COLUMN cor_secundaria VARCHAR(7) CHECK (cor_secundaria ~ '^#[0-9A-F]{6}$');

CREATE TABLE clube_escudo (
    clube_id      UUID        PRIMARY KEY REFERENCES clube (id),
    conteudo      BYTEA       NOT NULL,
    tipo          VARCHAR(10) NOT NULL CHECK (tipo IN ('PNG', 'JPEG', 'WEBP')),
    atualizado_em TIMESTAMPTZ NOT NULL
);
SELECT habilitar_isolamento_por_clube('clube_escudo');
