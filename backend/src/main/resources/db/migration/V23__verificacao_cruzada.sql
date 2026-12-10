-- T023: verificação cruzada. A confiança do fato passa a ser recalculada por assunto (o que o fato
-- afirma: placar de uma partida, um cartão, a disponibilidade de um atleta...). Ver
-- docs/03-coleta-e-verificacao.md, seção "Verificação cruzada".

ALTER TABLE fato_verificado
    -- Do que o fato fala e o que afirma; fatos com o mesmo assunto são comparados entre fontes.
    ADD COLUMN assunto              VARCHAR(200),
    ADD COLUMN sentido              VARCHAR(300),
    -- O texto só especula: não promove nem entra em conflito.
    ADD COLUMN especulado           BOOLEAN       NOT NULL DEFAULT false,
    -- Quando o fato vale (publicação da matéria ou coleta).
    ADD COLUMN referencia_em        TIMESTAMPTZ,
    -- Peso da fonte usado no último cálculo.
    ADD COLUMN peso_fonte           NUMERIC(3, 2),
    ADD COLUMN situacao             VARCHAR(12)   NOT NULL DEFAULT 'VIGENTE'
        CHECK (situacao IN ('VIGENTE', 'EM_CONFLITO', 'CONTESTADO', 'SUBSTITUIDO')),
    ADD COLUMN substituido_por      UUID REFERENCES fato_verificado (id),
    ADD COLUMN fontes_independentes INTEGER       NOT NULL DEFAULT 1,
    -- A fonte foi desativada: o fato fica, mas precisa ser reavaliado.
    ADD COLUMN reavaliar            BOOLEAN       NOT NULL DEFAULT false;

CREATE INDEX ix_fato_assunto ON fato_verificado (clube_id, assunto) WHERE assunto IS NOT NULL;
CREATE INDEX ix_fato_situacao ON fato_verificado (clube_id, situacao);

-- Fatos que já existiam: resultado encerrado e cartão ligado ganham assunto (os de texto, da T022,
-- recebem na próxima extração).
UPDATE fato_verificado f SET
    assunto = 'partida:' || f.partida_id,
    sentido = (f.valor ->> 'golsMandante') || ' x ' || (f.valor ->> 'golsVisitante')
WHERE f.tipo = 'RESULTADO' AND f.partida_id IS NOT NULL AND f.valor ->> 'situacao' = 'ENCERRADA';
UPDATE fato_verificado f SET assunto = 'cartao:' || f.entidade_id, sentido = f.valor ->> 'tipo'
WHERE f.tipo = 'CARTAO' AND f.entidade_id IS NOT NULL AND f.valor ? 'tipo';
UPDATE fato_verificado f SET referencia_em = f.coletado_em;
UPDATE fato_verificado f SET peso_fonte = d.peso_confianca FROM fonte_dados d WHERE d.id = f.fonte_id;
ALTER TABLE fato_verificado ALTER COLUMN referencia_em SET NOT NULL;

-- Histórico de cada fato: registro, mudança de valor, de confiança e de situação.
CREATE TABLE fato_historico (
    id           UUID          PRIMARY KEY,
    clube_id     UUID          NOT NULL REFERENCES clube (id),
    fato_id      UUID          NOT NULL REFERENCES fato_verificado (id),
    ocorrido_em  TIMESTAMPTZ   NOT NULL,
    evento       VARCHAR(12)   NOT NULL CHECK (evento IN ('REGISTRADO', 'ATUALIZADO', 'REAVALIADO', 'FONTE')),
    confianca    VARCHAR(25)   NOT NULL,
    situacao     VARCHAR(12)   NOT NULL,
    detalhe      VARCHAR(300)  NOT NULL
);
CREATE INDEX ix_fato_historico_clube ON fato_historico (clube_id);
CREATE INDEX ix_fato_historico_fato ON fato_historico (fato_id, ocorrido_em);
SELECT habilitar_isolamento_por_clube('fato_historico');

INSERT INTO fato_historico (id, clube_id, fato_id, ocorrido_em, evento, confianca, situacao, detalhe)
SELECT gen_random_uuid(), f.clube_id, f.id, f.registrado_em, 'REGISTRADO', f.confianca, f.situacao,
       'Registrado pela coleta da fonte'
FROM fato_verificado f;
