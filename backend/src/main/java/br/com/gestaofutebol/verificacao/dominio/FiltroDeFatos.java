package br.com.gestaofutebol.verificacao.dominio;

import java.time.Instant;
import java.util.UUID;

/** Filtros da consulta do analista; nulo = sem filtro. Período pela data da coleta, {@code ate} exclusivo. */
public record FiltroDeFatos(
        TipoDeFato tipo, UUID timeId, NivelDeConfianca confianca, SituacaoDoFato situacao, Instant de, Instant ate) {}
