package br.com.gestaofutebol.extracao.aplicacao;

import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Extração de fatos de texto (T022).
 *
 * @param conectores conectores cujas coletas trazem texto livre (padrão: rss)
 * @param itensPorColeta no máximo quantos itens novos de uma coleta entram na fila (o feed pode ser longo)
 * @param lote quantos textos de um clube são extraídos por rodada
 * @param maxTentativas com a IA fora do ar, quantas rodadas o texto espera antes de falhar
 */
@ConfigurationProperties("gf.extracao")
public record PropriedadesDaExtracao(Set<String> conectores, int itensPorColeta, int lote, int maxTentativas) {

    public PropriedadesDaExtracao {
        conectores = conectores == null || conectores.isEmpty() ? Set.of("rss") : Set.copyOf(conectores);
        itensPorColeta = itensPorColeta <= 0 ? 50 : itensPorColeta;
        lote = lote <= 0 ? 20 : lote;
        maxTentativas = maxTentativas <= 0 ? 3 : maxTentativas;
    }
}
