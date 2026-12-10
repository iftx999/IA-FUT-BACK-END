package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.Afirmacao;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.SecaoEscrita;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Sugestão do cruzamento que a comissão descartou (T030).
 *
 * @param afirmacao posição da sugestão na seção do cruzamento da versão em que foi descartada
 * @param chave resumo dos itens calculados que a sustentam, e não do texto do LLM
 */
public record SugestaoDescartada(
        UUID id,
        UUID partidaId,
        UUID relatorioId,
        int afirmacao,
        String chave,
        MotivoDoDescarte motivo,
        UUID descartadaPor,
        Instant descartadaEm) {

    /** Sugestões do relatório: as afirmações da seção do cruzamento, na ordem em que aparecem. */
    public static List<Afirmacao> sugestoesDe(RelatorioDoAdversario r) {
        return r.secoes().stream()
                .filter(s -> s.secao() == SecaoDoRelatorio.CRUZAMENTO)
                .map(SecaoEscrita::afirmacoes)
                .flatMap(List::stream)
                .toList();
    }

    /**
     * Identifica a sugestão pelos dados: outra redação com os mesmos itens é a mesma sugestão, e se um dado
     * mudar, é outra (volta a aparecer).
     */
    public static String chaveDe(RelatorioDoAdversario r, Afirmacao a) {
        String fundamento = a.itens().stream()
                .map(id -> r.itens().stream()
                        .filter(i -> i.id().equals(id))
                        .findFirst()
                        .orElse(null))
                .filter(Objects::nonNull)
                .map(ItemDoRelatorio::descricao)
                .distinct()
                .sorted()
                .reduce("", (x, y) -> x + "\n" + y);
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256").digest(fundamento.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
