package br.com.gestaofutebol.importacao.aplicacao;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param similaridadeMinima de 0 a 1: candidato menos parecido que isso nem é sugerido ao analista.
 *     Não liga nada sozinho: só nome idêntico (normalizado) e único liga sem revisão
 * @param conectoresFormatoPadrao códigos de conector cujo conteúdo já vem no formato padrão
 * @param reimportarAte quantas coletas com pendências da fonte são reimportadas quando o analista
 *     resolve um nome
 * @param resultadoManual o que fazer quando a fonte traz resultado final diferente do lançado à mão
 */
@ConfigurationProperties("gf.importacao")
public record PropriedadesDaImportacao(
        double similaridadeMinima,
        List<String> conectoresFormatoPadrao,
        int reimportarAte,
        ResultadoManual resultadoManual) {

    /** Resultado lançado à mão diante de uma fonte que diz outra coisa (T015). */
    public enum ResultadoManual {
        /** Mantém o lançamento e abre um conflito de fontes para o analista decidir. */
        SINALIZAR,
        /** A fonte vale: o resultado é trocado e deixa de ser manual. */
        SOBRESCREVER
    }

    public PropriedadesDaImportacao {
        conectoresFormatoPadrao = conectoresFormatoPadrao == null ? List.of() : List.copyOf(conectoresFormatoPadrao);
        resultadoManual = resultadoManual == null ? ResultadoManual.SINALIZAR : resultadoManual;
    }
}
