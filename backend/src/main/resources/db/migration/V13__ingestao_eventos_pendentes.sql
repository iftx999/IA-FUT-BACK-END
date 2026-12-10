-- T012: o agendador republica eventos de coleta não confirmados pelo broker. Para achar os clubes sem
-- contexto de clube, a função passa por cima da RLS e devolve só ids.
CREATE FUNCTION ingestao_clubes_com_evento_pendente(antes TIMESTAMPTZ)
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM coleta_bruta
    WHERE evento_publicado_em IS NULL AND status <> 'EM_ANDAMENTO' AND concluida_em < antes
$$;
REVOKE ALL ON FUNCTION ingestao_clubes_com_evento_pendente(TIMESTAMPTZ) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION ingestao_clubes_com_evento_pendente(TIMESTAMPTZ) TO ${app_role};
