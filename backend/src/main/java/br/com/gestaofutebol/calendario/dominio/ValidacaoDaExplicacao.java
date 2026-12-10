package br.com.gestaofutebol.calendario.dominio;

import br.com.gestaofutebol.ia.dominio.ExplicacaoRedigida;
import br.com.gestaofutebol.ia.dominio.ExplicacaoRedigida.Paragrafo;
import br.com.gestaofutebol.ia.dominio.NumerosDoTexto;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Última barreira da explicação do cenário (T033). A mesma regra do serviço de IA ({@code tarefas/cenario.py}):
 * todo parágrafo cita itens da simulação, só usa números que estão neles (em algarismos ou por extenso), só
 * afirma "garantido" ou "impossível" se o item citado afirma (ou com os pontos que o item exige) e nunca fala em probabilidade.
 */
public final class ValidacaoDaExplicacao {

    private static final Map<String, String> POR_EXTENSO = Map.ofEntries(
            Map.entry("dois", "2"),
            Map.entry("duas", "2"),
            Map.entry("tres", "3"),
            Map.entry("quatro", "4"),
            Map.entry("cinco", "5"),
            Map.entry("seis", "6"),
            Map.entry("sete", "7"),
            Map.entry("oito", "8"),
            Map.entry("nove", "9"),
            Map.entry("dez", "10"),
            Map.entry("onze", "11"),
            Map.entry("doze", "12"),
            Map.entry("treze", "13"),
            Map.entry("quatorze", "14"),
            Map.entry("catorze", "14"),
            Map.entry("quinze", "15"),
            Map.entry("dezesseis", "16"),
            Map.entry("dezessete", "17"),
            Map.entry("dezoito", "18"),
            Map.entry("dezenove", "19"),
            Map.entry("vinte", "20"),
            Map.entry("trinta", "30"));

    /** Uma certeza: o radical no texto, a afirmação no item e a condição de pontos que também a sustenta. */
    private record Certeza(String radical, String afirmada, Pattern comPontos) {

        boolean falta(String texto, String citado) {
            if (!texto.contains(radical) || citado.contains(afirmada)) {
                return false;
            }
            Set<String> doTexto = numeros(texto);
            return comPontos.matcher(citado).results().noneMatch(m -> doTexto.contains(m.group(1)));
        }
    }

    private static final List<Certeza> CERTEZAS = List.of(
            new Certeza("garant", "ja garantido", Pattern.compile("com (\\d+) pontos? ou mais, fica garantido")),
            new Certeza("imposs", "ja impossivel", Pattern.compile("com menos de (\\d+) pontos?, fica impossivel")));
    private static final List<String> PROIBIDOS = List.of("%", "probab", "provav", "por cento", "favorit");

    private ValidacaoDaExplicacao() {}

    /** @return motivos da recusa, sem o texto do LLM; vazio se a explicação pode ser mostrada */
    public static List<String> motivos(ExplicacaoRedigida explicacao, List<TextoDoCenario.Item> itens) {
        Map<String, String> descricoes =
                itens.stream().collect(Collectors.toMap(TextoDoCenario.Item::id, TextoDoCenario.Item::descricao));
        List<String> motivos = new ArrayList<>();
        if (explicacao.paragrafos().isEmpty()) {
            motivos.add("explicação vazia");
        }
        for (int i = 0; i < explicacao.paragrafos().size(); i++) {
            Paragrafo p = explicacao.paragrafos().get(i);
            String onde = "paragrafos." + i + ": ";
            if (p.texto() == null || p.texto().isBlank() || p.citacoes().isEmpty()) {
                motivos.add(onde + "sem texto ou sem citação");
                continue;
            }
            if (!descricoes.keySet().containsAll(p.citacoes())) {
                motivos.add(onde + "cita item que não está na simulação");
                continue;
            }
            String citado = p.citacoes().stream().map(descricoes::get).collect(Collectors.joining(" "));
            String texto = simplificar(p.texto());
            Set<String> inventados = numeros(p.texto());
            inventados.removeAll(numeros(citado));
            if (!inventados.isEmpty()) {
                motivos.add(onde + "número que não está nos itens citados");
            }
            String base = simplificar(citado);
            if (CERTEZAS.stream().anyMatch(c -> c.falta(texto, base))) {
                motivos.add(onde + "certeza que os itens citados não dão");
            }
            if (PROIBIDOS.stream().anyMatch(texto::contains)) {
                motivos.add(onde + "fala em probabilidade, que não foi calculada");
            }
        }
        return motivos;
    }

    private static Set<String> numeros(String texto) {
        Set<String> todos = NumerosDoTexto.de(texto);
        Arrays.stream(simplificar(texto).split("[^a-z]+"))
                .filter(POR_EXTENSO::containsKey)
                .forEach(palavra -> todos.add(POR_EXTENSO.get(palavra)));
        return todos;
    }

    private static String simplificar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
