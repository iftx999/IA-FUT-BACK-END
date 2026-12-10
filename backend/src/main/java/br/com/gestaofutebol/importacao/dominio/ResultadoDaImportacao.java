package br.com.gestaofutebol.importacao.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * O que a importação fez com uma coleta. {@code COM_PENDENCIAS}: algo ficou esperando a revisão de um
 * nome (a coleta é reimportada quando o analista resolve). {@code INVALIDA}: o conteúdo não foi lido e
 * nada entrou.
 */
public record ResultadoDaImportacao(
        UUID coletaId,
        UUID clubeId,
        UUID fonteId,
        Situacao situacao,
        int partidasImportadas,
        int partidasPendentes,
        int cartoesImportados,
        int cartoesPendentes,
        int cartoesRecusados,
        String erro,
        Instant processadaEm) {

    public enum Situacao {
        COMPLETA,
        COM_PENDENCIAS,
        INVALIDA
    }

    public static final int TAMANHO_MAXIMO_ERRO = 300;

    public ResultadoDaImportacao {
        if (erro != null && erro.length() > TAMANHO_MAXIMO_ERRO) {
            erro = erro.substring(0, TAMANHO_MAXIMO_ERRO);
        }
    }
}
