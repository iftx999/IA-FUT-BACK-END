package br.com.gestaofutebol.verificacao.dominio;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Um fato que acabou de sair de uma coleta, antes de ganhar origem e confiança.
 *
 * @param chaveExterna id do item na fonte (partida, cartão)
 * @param valor dado estruturado como a fonte informou (campos em texto, na ordem de leitura)
 * @param descricao frase curta para as telas ("Grêmio 2 x 1 São Paulo")
 * @param partidaId partida do sistema a que o fato se refere, se houver
 * @param entidadeId item do sistema que o fato alimentou (partida ou cartão), se houver
 * @param times times do sistema citados pelo fato
 */
public record NovoFato(
        TipoDeFato tipo,
        String chaveExterna,
        Map<String, String> valor,
        String descricao,
        UUID partidaId,
        UUID entidadeId,
        List<UUID> times) {

    public static final int TAMANHO_MAXIMO_DESCRICAO = 300;

    public NovoFato {
        Objects.requireNonNull(tipo, "tipo");
        if (chaveExterna == null || chaveExterna.isBlank()) {
            throw new IllegalArgumentException("o fato precisa da chave da fonte");
        }
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("o fato precisa de uma descrição");
        }
        if (descricao.length() > TAMANHO_MAXIMO_DESCRICAO) {
            descricao = descricao.substring(0, TAMANHO_MAXIMO_DESCRICAO);
        }
        var copia = new LinkedHashMap<String, String>();
        Objects.requireNonNull(valor, "valor").forEach((k, v) -> {
            if (v != null) {
                copia.put(k, v);
            }
        });
        valor = Collections.unmodifiableMap(copia);
        times = times == null ? List.of() : List.copyOf(times);
    }
}
