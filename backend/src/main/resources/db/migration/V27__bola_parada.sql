-- T027: cobrança de pênalti vira fato verificado (importação da API-Football). Ver docs/04-ia-adversario.md
-- e ADR 0015. Faltas e escanteios ainda não têm fonte: o dossiê os mostra como "sem dado".

ALTER TABLE fato_verificado DROP CONSTRAINT fato_verificado_tipo_check;
ALTER TABLE fato_verificado ADD CONSTRAINT fato_verificado_tipo_check CHECK (tipo IN
    ('RESULTADO', 'CARTAO', 'PENALTI', 'SUSPENSAO', 'LESAO_INFORMADA', 'RETORNO', 'PROVAVEL_ESCALACAO',
     'MUDANCA_TATICA'));
