-- T028: quem lê o relatório do adversário, além de GESTOR, COMISSAO_TECNICA e ANALISTA, que leem sempre.
-- Sem linha, vale o padrão (ninguém mais). perfis_liberados: perfis separados por vírgula.

CREATE TABLE regra_relatorio_adversario (
    clube_id         UUID         PRIMARY KEY REFERENCES clube (id),
    perfis_liberados VARCHAR(100) NOT NULL DEFAULT ''
        CHECK (perfis_liberados ~ '^((PREPARACAO_FISICA|MEDICO)(,(PREPARACAO_FISICA|MEDICO))*)?$'),
    atualizado_por   UUID         NOT NULL REFERENCES usuario (id),
    atualizado_em    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
SELECT habilitar_isolamento_por_clube('regra_relatorio_adversario');
