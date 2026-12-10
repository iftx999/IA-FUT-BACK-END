package br.com.gestaofutebol.extracao.dominio;

import br.com.gestaofutebol.ia.dominio.FatosExtraidos.FatoExtraido;
import br.com.gestaofutebol.verificacao.dominio.NovoFato;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Transforma o fato que a IA extraiu em fato candidato. Regras (T022): sem trecho de origem, o fato é
 * descartado; tipo fora da lista também; o trecho é guardado curto, só como evidência interna.
 */
public final class ConversaoDeFatos {

    public static final int TAMANHO_MAXIMO_TRECHO = 300;
    static final int TAMANHO_MAXIMO_VALOR = 300;

    private ConversaoDeFatos() {}

    /**
     * Time e atleta do sistema ligados ao fato, quando a reconciliação achou.
     *
     * @param atletaId só atleta do elenco do clube
     */
    public record Ligacao(UUID timeId, UUID atletaId) {
        public static final Ligacao NENHUMA = new Ligacao(null, null);
    }

    /**
     * @param especulado o texto fala em possibilidade: nunca passa de RUMOR
     */
    public record FatoCandidato(NovoFato fato, String url, boolean especulado) {}

    public static Optional<TipoDeFato> tipo(String tipoExtraido) {
        if (tipoExtraido == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(
                switch (tipoExtraido) {
                    case "LESAO" -> TipoDeFato.LESAO_INFORMADA;
                    case "SUSPENSAO" -> TipoDeFato.SUSPENSAO;
                    case "RETORNO" -> TipoDeFato.RETORNO;
                    case "PROVAVEL_ESCALACAO" -> TipoDeFato.PROVAVEL_ESCALACAO;
                    case "MUDANCA_TATICA" -> TipoDeFato.MUDANCA_TATICA;
                    default -> null;
                });
    }

    /** Vazio quando o fato não tem trecho, sujeito ou tipo permitido. */
    public static Optional<FatoCandidato> converter(
            TextoColetado texto, FatoExtraido extraido, Ligacao ligacao, String modelo, String versaoPrompt) {
        Optional<TipoDeFato> tipo = tipo(extraido.tipo());
        String trecho = limpo(extraido.trecho());
        String atleta = limpo(extraido.atleta());
        String time = limpo(extraido.time());
        String descricao = limpo(extraido.descricao());
        if (tipo.isEmpty() || trecho == null || (atleta == null && time == null) || descricao == null) {
            return Optional.empty();
        }
        Map<String, String> valor = new LinkedHashMap<>();
        valor.put("atleta", atleta);
        valor.put("time", time);
        valor.put("valor", cortar(limpo(extraido.valor()), TAMANHO_MAXIMO_VALOR));
        valor.put("trecho", cortar(trecho, TAMANHO_MAXIMO_TRECHO));
        valor.put("certeza", extraido.certeza());
        valor.put("titulo", texto.titulo());
        valor.put(
                "publicadoEm",
                Optional.ofNullable(texto.publicadoEm()).map(Instant::toString).orElse(null));
        valor.put("modelo", modelo);
        valor.put("versaoPrompt", versaoPrompt);
        String chave = texto.chave()
                + ":"
                + ItemDeTexto.chaveDe(tipo.get() + "|" + normal(atleta) + "|" + normal(time))
                        .substring(0, 16);
        NovoFato fato = new NovoFato(
                tipo.get(),
                chave,
                valor,
                descricao,
                null,
                ligacao.atletaId(),
                ligacao.timeId() == null ? List.of() : List.of(ligacao.timeId()));
        return Optional.of(new FatoCandidato(fato, texto.url(), !"AFIRMADO".equals(extraido.certeza())));
    }

    private static String limpo(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static String normal(String s) {
        return s == null ? "" : s.toLowerCase(java.util.Locale.ROOT);
    }

    private static String cortar(String s, int maximo) {
        return s == null || s.length() <= maximo ? s : s.substring(0, maximo);
    }
}
