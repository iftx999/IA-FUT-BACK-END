package br.com.gestaofutebol.verificacao.dominio;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Regra de confiança da T023, determinística e sem LLM. Recebe todos os fatos de um assunto e devolve a
 * avaliação de cada um:
 *
 * <ol>
 *   <li><b>Tempo</b> (assunto que muda com o tempo): de cada fonte vale só o fato mais recente; e fato
 *       mais velho que {@code janela} em relação ao mais recente do assunto é SUBSTITUIDO.
 *   <li><b>Conflito</b>: entre os fatos vigentes, afirmados e de fonte ativa, sentidos opostos geram
 *       conflito. Se só um lado tem fonte oficial, o outro lado fica CONTESTADO (RUMOR); senão, os dois
 *       lados ficam EM_CONFLITO.
 *   <li><b>Confiança</b>: fonte oficial dá OFICIAL; duas ou mais origens independentes com o mesmo
 *       sentido, somando pelo menos {@code pesoMinimo} (o maior peso de cada origem), dão
 *       CONFIRMADO_POR_VARIAS; o resto é RUMOR. Especulado é sempre RUMOR e não confirma nada.
 * </ol>
 *
 * Origens independentes: veja {@link Afirmacao#mesmaOrigemQue}.
 */
public final class VerificacaoCruzada {

    /**
     * @param fontesIndependentes origens independentes que sustentam o mesmo sentido (contando a dele)
     */
    public record Avaliacao(
            NivelDeConfianca confianca,
            SituacaoDoFato situacao,
            UUID substituidoPor,
            int fontesIndependentes,
            String motivo) {}

    private final Duration janela;
    private final BigDecimal pesoMinimo;

    public VerificacaoCruzada(Duration janela, BigDecimal pesoMinimo) {
        if (janela == null || janela.isNegative() || janela.isZero()) {
            throw new IllegalArgumentException("janela precisa ser positiva");
        }
        this.janela = janela;
        this.pesoMinimo = Objects.requireNonNull(pesoMinimo);
    }

    public Map<UUID, Avaliacao> avaliar(String assunto, List<Afirmacao> afirmacoes) {
        NaturezaDoAssunto natureza = NaturezaDoAssunto.de(assunto);
        Map<UUID, Avaliacao> resultado = new LinkedHashMap<>();
        Map<UUID, UUID> substituidos = substituicoes(natureza, afirmacoes);
        List<Afirmacao> vigentes = afirmacoes.stream()
                .filter(a -> !substituidos.containsKey(a.fatoId()))
                .toList();
        List<Afirmacao> participantes =
                vigentes.stream().filter(Afirmacao::participa).toList();

        // Lados em disputa (por lado do sentido) entre os participantes.
        Map<String, List<Afirmacao>> lados = participantes.stream()
                .collect(Collectors.groupingBy(
                        a -> natureza.lado(a.sentido()), LinkedHashMap::new, Collectors.toList()));
        Set<String> emDisputa = new LinkedHashSet<>();
        List<String> chaves = new ArrayList<>(lados.keySet());
        for (int i = 0; i < chaves.size(); i++) {
            for (int j = i + 1; j < chaves.size(); j++) {
                String a = lados.get(chaves.get(i)).getFirst().sentido();
                String b = lados.get(chaves.get(j)).getFirst().sentido();
                if (natureza.opostos(a, b)) {
                    emDisputa.add(chaves.get(i));
                    emDisputa.add(chaves.get(j));
                }
            }
        }
        Set<String> ladosOficiais = emDisputa.stream()
                .filter(l -> lados.get(l).stream().anyMatch(a -> a.confiancaPropria() == NivelDeConfianca.OFICIAL))
                .collect(Collectors.toSet());
        boolean oficialDecide = !emDisputa.isEmpty() && ladosOficiais.size() == 1;

        for (Afirmacao a : afirmacoes) {
            UUID por = substituidos.get(a.fatoId());
            if (por != null) {
                resultado.put(
                        a.fatoId(),
                        new Avaliacao(
                                a.confiancaPropria(),
                                SituacaoDoFato.SUBSTITUIDO,
                                por,
                                1,
                                "Substituído por informação mais recente"));
                continue;
            }
            String lado = natureza.lado(a.sentido());
            if (a.participa() && emDisputa.contains(lado)) {
                if (oficialDecide && !ladosOficiais.contains(lado)) {
                    resultado.put(
                            a.fatoId(),
                            new Avaliacao(
                                    NivelDeConfianca.RUMOR,
                                    SituacaoDoFato.CONTESTADO,
                                    null,
                                    1,
                                    "Contestado por fonte oficial"));
                    continue;
                }
                if (!oficialDecide) {
                    resultado.put(
                            a.fatoId(),
                            new Avaliacao(
                                    a.confiancaPropria(),
                                    SituacaoDoFato.EM_CONFLITO,
                                    null,
                                    1,
                                    "Fontes dizem coisas opostas"));
                    continue;
                }
            }
            resultado.put(a.fatoId(), confianca(a, participantes));
        }
        return resultado;
    }

    private Avaliacao confianca(Afirmacao a, List<Afirmacao> participantes) {
        if (!a.participa()) {
            String motivo = a.especulado() ? "O texto só especula" : "Fonte desativada: aguarda reavaliação";
            return new Avaliacao(a.confiancaPropria(), SituacaoDoFato.VIGENTE, null, 1, motivo);
        }
        List<Afirmacao> concordantes = participantes.stream()
                .filter(o -> o.sentido().equals(a.sentido()))
                .toList();
        List<List<Afirmacao>> origens = origens(concordantes);
        int n = origens.size();
        if (a.confiancaPropria() == NivelDeConfianca.OFICIAL) {
            return new Avaliacao(NivelDeConfianca.OFICIAL, SituacaoDoFato.VIGENTE, null, n, "Fonte oficial");
        }
        BigDecimal soma = origens.stream()
                .map(o -> o.stream()
                        .map(Afirmacao::peso)
                        .max(Comparator.naturalOrder())
                        .orElse(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (n >= 2 && soma.compareTo(pesoMinimo) >= 0) {
            return new Avaliacao(
                    NivelDeConfianca.CONFIRMADO_POR_VARIAS,
                    SituacaoDoFato.VIGENTE,
                    null,
                    n,
                    "Confirmado por " + n + " fontes independentes");
        }
        String motivo = n >= 2
                ? n + " fontes independentes, mas o peso somado ("
                        + soma.stripTrailingZeros().toPlainString() + ") não chega a "
                        + pesoMinimo.stripTrailingZeros().toPlainString()
                : "Uma só origem";
        return new Avaliacao(NivelDeConfianca.RUMOR, SituacaoDoFato.VIGENTE, null, n, motivo);
    }

    /** Agrupa por origem: fatos ligados por {@link Afirmacao#mesmaOrigemQue} (transitivo). */
    static List<List<Afirmacao>> origens(List<Afirmacao> afirmacoes) {
        int n = afirmacoes.size();
        int[] pai = new int[n];
        for (int i = 0; i < n; i++) {
            pai[i] = i;
        }
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (afirmacoes.get(i).mesmaOrigemQue(afirmacoes.get(j))) {
                    pai[raiz(pai, i)] = raiz(pai, j);
                }
            }
        }
        Map<Integer, List<Afirmacao>> grupos = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            grupos.computeIfAbsent(raiz(pai, i), k -> new ArrayList<>()).add(afirmacoes.get(i));
        }
        return List.copyOf(grupos.values());
    }

    private static int raiz(int[] pai, int i) {
        while (pai[i] != i) {
            pai[i] = pai[pai[i]];
            i = pai[i];
        }
        return i;
    }

    /** fato substituído → fato que o substituiu. */
    private Map<UUID, UUID> substituicoes(NaturezaDoAssunto natureza, List<Afirmacao> afirmacoes) {
        Map<UUID, UUID> substituidos = new HashMap<>();
        if (!natureza.mudaComOTempo() || afirmacoes.isEmpty()) {
            return substituidos;
        }
        Comparator<Afirmacao> ordem =
                Comparator.comparing(Afirmacao::referenciaEm).thenComparing(Afirmacao::fatoId);
        Map<UUID, Afirmacao> maisRecenteDaFonte = new HashMap<>();
        for (Afirmacao a : afirmacoes) {
            maisRecenteDaFonte.merge(a.fonteId(), a, (x, y) -> ordem.compare(x, y) >= 0 ? x : y);
        }
        List<Afirmacao> base = afirmacoes.stream().filter(Afirmacao::fonteAtiva).toList();
        Afirmacao maisRecente =
                (base.isEmpty() ? afirmacoes : base).stream().max(ordem).orElseThrow();
        var limite = maisRecente.referenciaEm().minus(janela);
        for (Afirmacao a : afirmacoes) {
            Afirmacao daFonte = maisRecenteDaFonte.get(a.fonteId());
            if (!daFonte.fatoId().equals(a.fatoId())) {
                substituidos.put(a.fatoId(), daFonte.fatoId());
            } else if (a.referenciaEm().isBefore(limite)) {
                substituidos.put(a.fatoId(), maisRecente.fatoId());
            }
        }
        return substituidos;
    }
}
