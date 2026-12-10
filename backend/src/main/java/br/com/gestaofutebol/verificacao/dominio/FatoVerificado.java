package br.com.gestaofutebol.verificacao.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dado externo com origem, data e confiança (T014). {@code times} e {@code nomesDosTimes} seguem a
 * mesma ordem.
 *
 * @param situacao diante das outras fontes sobre o mesmo assunto (T023)
 * @param fontesIndependentes origens independentes que sustentam o mesmo dado
 * @param pesoDaFonte peso da fonte usado no último cálculo
 * @param reavaliar a fonte foi desativada depois que o fato entrou
 */
public record FatoVerificado(
        UUID id,
        TipoDeFato tipo,
        String chaveExterna,
        Map<String, String> valor,
        String descricao,
        NivelDeConfianca confianca,
        OrigemDoFato origem,
        UUID partidaId,
        UUID entidadeId,
        List<UUID> times,
        List<String> nomesDosTimes,
        Instant registradoEm,
        Instant atualizadoEm,
        SituacaoDoFato situacao,
        int fontesIndependentes,
        BigDecimal pesoDaFonte,
        boolean reavaliar) {}
