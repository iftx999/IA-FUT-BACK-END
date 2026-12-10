package br.com.gestaofutebol.importacao.aplicacao;

import br.com.gestaofutebol.importacao.dominio.NomeNaFonte;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Liga nomes citados em texto livre (T022) a times e atletas do sistema com a mesma regra da importação:
 * só nome idêntico e único liga sozinho; o resto vai para a revisão do analista, com sugestões, e o que
 * ele decidir vale para as próximas citações. Como o texto não traz id, a chave na fonte é o nome
 * normalizado. Uso interno, na transação e no contexto do clube.
 */
@Component
public class NomesCitados {

    static final String PREFIXO = "texto:";
    private static final int TAMANHO_MAXIMO_CHAVE = 120;

    private final Reconciliacao reconciliacao;
    private final CandidatosDoSistema candidatos;

    NomesCitados(Reconciliacao reconciliacao, CandidatosDoSistema candidatos) {
        this.reconciliacao = reconciliacao;
        this.candidatos = candidatos;
    }

    /** Time citado (times são globais: Série A e B). */
    public Optional<UUID> time(UUID clubeId, UUID fonteId, String nome, Instant agora) {
        return ligar(clubeId, fonteId, TipoDeEntidade.TIME, nome, agora);
    }

    /**
     * Atleta do elenco do clube. Só chame quando o texto fala do próprio clube: atleta de outro time não
     * tem cadastro e não deve ser comparado com o elenco.
     */
    public Optional<UUID> atletaDoClube(UUID clubeId, UUID fonteId, String nome, Instant agora) {
        return ligar(clubeId, fonteId, TipoDeEntidade.ATLETA, nome, agora);
    }

    private Optional<UUID> ligar(UUID clubeId, UUID fonteId, TipoDeEntidade tipo, String nome, Instant agora) {
        if (nome == null || nome.isBlank()) {
            return Optional.empty();
        }
        String normalizado = NomeNaFonte.normalizar(nome, tipo);
        if (normalizado.isEmpty()) {
            return Optional.empty();
        }
        String chave = PREFIXO + normalizado;
        if (chave.length() > TAMANHO_MAXIMO_CHAVE) {
            chave = chave.substring(0, TAMANHO_MAXIMO_CHAVE);
        }
        String exibido = nome.strip().length() > 200 ? nome.strip().substring(0, 200) : nome.strip();
        return reconciliacao.ligar(
                clubeId, fonteId, tipo, chave, exibido, () -> candidatos.de(tipo, clubeId, OptionalInt.empty()), agora);
    }
}
