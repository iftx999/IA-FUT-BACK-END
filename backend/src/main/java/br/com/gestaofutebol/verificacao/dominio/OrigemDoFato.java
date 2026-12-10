package br.com.gestaofutebol.verificacao.dominio;

import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.time.Instant;
import java.util.UUID;

/** De onde veio o fato: a fonte, a coleta mais recente que o trouxe e quando ela aconteceu. */
public record OrigemDoFato(
        UUID fonteId, String fonte, TipoDeFonte tipoDaFonte, UUID coletaId, String url, Instant coletadoEm) {}
