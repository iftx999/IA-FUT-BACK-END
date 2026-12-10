package br.com.gestaofutebol.verificacao.dominio;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Do que o fato fala ({@code assunto}) e o que afirma ({@code sentido}). Fatos de fontes diferentes com
 * o mesmo assunto são comparados pela verificação cruzada (T023). Fato sem assunto (resultado em
 * andamento, cartão de adversário, fato sem atleta nem time) vale só pela própria fonte.
 */
public record AssuntoDoFato(String assunto, String sentido) {

    public static final String DISPONIVEL = "DISPONIVEL";
    static final int TAMANHO_MAXIMO_ASSUNTO = 200;
    static final int TAMANHO_MAXIMO_SENTIDO = 300;

    public AssuntoDoFato {
        assunto = cortar(assunto, TAMANHO_MAXIMO_ASSUNTO);
        sentido = cortar(sentido, TAMANHO_MAXIMO_SENTIDO);
    }

    public NaturezaDoAssunto natureza() {
        return NaturezaDoAssunto.de(assunto);
    }

    public static Optional<AssuntoDoFato> de(NovoFato f) {
        return de(f.tipo(), f.valor(), f.partidaId(), f.entidadeId(), f.times());
    }

    public static Optional<AssuntoDoFato> de(
            TipoDeFato tipo, Map<String, String> valor, UUID partidaId, UUID entidadeId, List<UUID> times) {
        return switch (tipo) {
            case RESULTADO -> {
                if (partidaId == null
                        || !"ENCERRADA".equals(valor.get("situacao"))
                        || valor.get("golsMandante") == null
                        || valor.get("golsVisitante") == null) {
                    yield Optional.empty();
                }
                yield Optional.of(new AssuntoDoFato(
                        "partida:" + partidaId, valor.get("golsMandante") + " x " + valor.get("golsVisitante")));
            }
            case CARTAO ->
                entidadeId == null || valor.get("tipo") == null
                        ? Optional.empty()
                        : Optional.of(new AssuntoDoFato("cartao:" + entidadeId, valor.get("tipo")));
            // O mesmo lance em duas fontes: partida, time e minuto (sem minuto, não há como casar).
            case PENALTI ->
                partidaId == null || valor.get("minuto") == null || valor.get("resultado") == null
                        ? Optional.empty()
                        : Optional.of(new AssuntoDoFato(
                                "penalti:" + partidaId + ":" + chaveDoTime(valor, times) + ":" + valor.get("minuto"),
                                valor.get("resultado")));
            // Cada fonte escreve o nome do seu jeito ("J. Alonso", "Junior Alonso"): comparar o texto criaria
            // conflito falso. Vale só pela própria fonte.
            case ESCALACAO -> Optional.empty();
            case LESAO_INFORMADA, SUSPENSAO, RETORNO -> {
                String atleta = entidadeId != null
                        ? "atleta:" + entidadeId
                        : Optional.ofNullable(normalizar(valor.get("atleta")))
                                .map(n -> "nome:" + n + "@" + chaveDoTime(valor, times))
                                .orElse(null);
                String sentido = switch (tipo) {
                    case LESAO_INFORMADA -> "INDISPONIVEL:LESAO";
                    case SUSPENSAO -> "INDISPONIVEL:SUSPENSAO";
                    default -> DISPONIVEL;
                };
                yield atleta == null
                        ? Optional.empty()
                        : Optional.of(new AssuntoDoFato("disponibilidade:" + atleta, sentido));
            }
            case PROVAVEL_ESCALACAO, MUDANCA_TATICA -> {
                String time = chaveDoTime(valor, times);
                String sentido = normalizar(valor.get("valor"));
                String prefixo = tipo == TipoDeFato.PROVAVEL_ESCALACAO ? "escalacao:" : "tatica:";
                yield time.isEmpty() || sentido == null
                        ? Optional.empty()
                        : Optional.of(new AssuntoDoFato(prefixo + time, sentido));
            }
        };
    }

    private static String chaveDoTime(Map<String, String> valor, List<UUID> times) {
        if (times != null && !times.isEmpty()) {
            return "time:" + times.getFirst();
        }
        String nome = normalizar(valor.get("time"));
        return nome == null ? "" : "nome:" + nome;
    }

    /** Minúsculas, sem acento, pontuação nem espaço repetido; nulo se não sobrar nada. */
    public static String normalizar(String texto) {
        if (texto == null) {
            return null;
        }
        String s = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .strip();
        return s.isEmpty() ? null : s;
    }

    private static String cortar(String s, int maximo) {
        return s == null || s.length() <= maximo ? s : s.substring(0, maximo);
    }
}
