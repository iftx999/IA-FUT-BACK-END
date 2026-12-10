package br.com.gestaofutebol.ingestao.dominio;

import java.time.Duration;
import java.util.UUID;

/** O que o conector recebe: a fonte configurada e o jogo que motivou a coleta. */
public record ContextoDeColeta(UUID clubeId, FonteDados fonte, PartidaParaColeta partida, Duration antecedencia) {}
