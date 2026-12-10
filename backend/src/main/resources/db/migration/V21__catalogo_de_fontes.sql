-- T020: catálogo de fontes configurável.

-- Quem adicionou a fonte e quando confirmou que o clube tem direito de coletar dela. Nulo nas fontes
-- cadastradas antes da T020.
ALTER TABLE fonte_dados ADD COLUMN adicionada_por UUID REFERENCES usuario (id);
ALTER TABLE fonte_dados ADD COLUMN direito_confirmado_em TIMESTAMPTZ;

-- Regras do catálogo por clube. Sem linha, vale o padrão (GESTOR e ANALISTA adicionam).
CREATE TABLE regra_catalogo_fontes (
    clube_id      UUID         PRIMARY KEY REFERENCES clube (id),
    quem_adiciona VARCHAR(30)  NOT NULL CHECK (quem_adiciona IN ('SO_GESTOR', 'GESTOR_E_ANALISTA', 'TODOS')),
    atualizado_por UUID        NOT NULL REFERENCES usuario (id),
    atualizado_em TIMESTAMPTZ  NOT NULL DEFAULT now()
);
SELECT habilitar_isolamento_por_clube('regra_catalogo_fontes');
