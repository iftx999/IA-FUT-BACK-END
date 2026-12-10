-- T026: relatório automático após cada jogo. Cada linha é uma execução: o relatório inicial aberto pelo
-- encerramento de uma partida do clube, ou uma revisão antes do próximo jogo (48 h, 24 h, 2 h).
CREATE TABLE relatorio_automatico (
    id                    UUID PRIMARY KEY,
    clube_id              UUID        NOT NULL REFERENCES clube (id),
    -- Conferida no commit: a importação cria a partida já encerrada na mesma transação, e o JPA só grava
    -- a partida no fim dela.
    partida_encerrada_id  UUID        NOT NULL REFERENCES partida (id) DEFERRABLE INITIALLY DEFERRED,
    -- Próximo jogo; nulo enquanto o inicial espera o calendário.
    partida_id            UUID        REFERENCES partida (id),
    -- Antecedência da revisão em minutos; 0 no relatório inicial.
    marco_min             INTEGER     NOT NULL CHECK (marco_min >= 0),
    situacao              VARCHAR(20) NOT NULL CHECK (situacao IN
        ('AGUARDANDO_JOGO', 'AGENDADA', 'COLETANDO', 'CONCLUIDA', 'FALHOU', 'DESCARTADA')),
    coletas               UUID[]      NOT NULL DEFAULT '{}',
    coleta_iniciada_em    TIMESTAMPTZ,
    relatorio_id          UUID        REFERENCES relatorio_adversario (id),
    tentativas            INTEGER     NOT NULL DEFAULT 0,
    -- Mensagem do sistema (tipo da falha); nunca texto do LLM.
    ultimo_erro           VARCHAR(500),
    proxima_tentativa_em  TIMESTAMPTZ,
    avisou_sem_jogo       BOOLEAN     NOT NULL DEFAULT FALSE,
    -- Trava de quem leva a execução adiante (mais de uma instância do back-end).
    travada_ate           TIMESTAMPTZ,
    criada_em             TIMESTAMPTZ NOT NULL,
    atualizada_em         TIMESTAMPTZ NOT NULL,
    -- O mesmo encerramento nunca abre dois relatórios iniciais, nem duas revisões do mesmo marco.
    CONSTRAINT uq_relatorio_automatico UNIQUE (clube_id, partida_encerrada_id, marco_min)
);
CREATE INDEX ix_relatorio_automatico_clube ON relatorio_automatico (clube_id);
CREATE INDEX ix_relatorio_automatico_abertas ON relatorio_automatico (clube_id, situacao)
    WHERE situacao IN ('AGUARDANDO_JOGO', 'AGENDADA', 'COLETANDO');
CREATE INDEX ix_relatorio_automatico_partida ON relatorio_automatico (partida_id);
SELECT habilitar_isolamento_por_clube('relatorio_automatico');

-- Clubes com execução aberta, para o agendador (que roda sem clube no contexto).
CREATE FUNCTION relatorio_automatico_clubes_com_abertas()
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM relatorio_automatico
    WHERE situacao IN ('AGUARDANDO_JOGO', 'AGENDADA', 'COLETANDO')
$$;
REVOKE ALL ON FUNCTION relatorio_automatico_clubes_com_abertas() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION relatorio_automatico_clubes_com_abertas() TO ${app_role};

-- Alertas do relatório automático e link do alerta para a tela que ele abre.
ALTER TABLE notificacao ADD COLUMN link VARCHAR(300);
ALTER TABLE regra_alerta DROP CONSTRAINT regra_alerta_tipo_check;
ALTER TABLE regra_alerta ADD CONSTRAINT regra_alerta_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO',
     'RELATORIO_PRONTO', 'RELATORIO_ATUALIZADO', 'RELATORIO_AUTOMATICO'));
ALTER TABLE notificacao DROP CONSTRAINT notificacao_tipo_check;
ALTER TABLE notificacao ADD CONSTRAINT notificacao_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO',
     'RELATORIO_PRONTO', 'RELATORIO_ATUALIZADO', 'RELATORIO_AUTOMATICO'));
ALTER TABLE preferencia_notificacao DROP CONSTRAINT preferencia_notificacao_tipo_check;
ALTER TABLE preferencia_notificacao ADD CONSTRAINT preferencia_notificacao_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO',
     'RELATORIO_PRONTO', 'RELATORIO_ATUALIZADO', 'RELATORIO_AUTOMATICO'));
