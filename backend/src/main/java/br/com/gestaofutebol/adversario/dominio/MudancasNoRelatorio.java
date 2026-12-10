package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.SecaoEscrita;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * O que mudou entre duas versões do relatório (T026). Compara os itens do dossiê e as frases de "sem
 * dado", que o sistema escreve, e não o texto do LLM: redação diferente com os mesmos dados não é
 * mudança. Puro.
 *
 * <p>Dentro de uma seção, item que saiu e item que entrou com o mesmo assunto (o texto antes do
 * primeiro ":", quando é único na seção) viram uma mudança só ("agora: ...").
 */
public final class MudancasNoRelatorio {

    private MudancasNoRelatorio() {}

    /** Tipo de mudança de uma linha (item do dossiê ou "sem dado") entre duas versões. */
    public enum Tipo {
        /** Linha nova. */
        NOVO,
        /** Linha que saiu. */
        SAIU,
        /** O mesmo assunto com outro texto ("agora: ..."); {@code anterior} é o texto de antes. */
        MUDOU,
        /** Mesma linha, selo diferente. */
        SELO
    }

    /**
     * Uma mudança, para a tela comparar versões (T028).
     *
     * @param anterior texto de antes (MUDOU) ou nulo
     * @param seloAntes selo de antes (SELO, MUDOU, SAIU); nulo em "sem dado"
     * @param seloAgora selo de agora (SELO, MUDOU, NOVO); nulo em "sem dado"
     */
    public record Mudanca(
            SecaoDoRelatorio secao,
            Tipo tipo,
            String texto,
            String anterior,
            SeloDoRelatorio seloAntes,
            SeloDoRelatorio seloAgora) {

        /** Frase do aviso (T026): "Seção, agora: ...". */
        public String frase() {
            String titulo = secao.titulo();
            return switch (tipo) {
                case NOVO -> titulo + ", novo: " + texto;
                case SAIU -> titulo + ", saiu: " + texto;
                case MUDOU -> titulo + ", agora: " + texto;
                case SELO ->
                    titulo + ", selo de \"" + texto + "\": " + seloAntes.rotulo() + " para " + seloAgora.rotulo();
            };
        }
    }

    /** @return uma frase por mudança, na ordem das seções */
    public static List<String> entre(RelatorioDoAdversario anterior, RelatorioDoAdversario atual) {
        return comparar(anterior, atual).stream().map(Mudanca::frase).toList();
    }

    /** @return as mudanças na ordem das seções: mudou, novo, saiu, selo */
    public static List<Mudanca> comparar(RelatorioDoAdversario anterior, RelatorioDoAdversario atual) {
        List<Mudanca> mudancas = new ArrayList<>();
        for (SecaoDoRelatorio secao : SecaoDoRelatorio.values()) {
            Map<String, SeloDoRelatorio> antes = linhas(anterior, secao);
            Map<String, SeloDoRelatorio> agora = linhas(atual, secao);
            List<String> sairam = new ArrayList<>(
                    antes.keySet().stream().filter(l -> !agora.containsKey(l)).toList());
            List<String> entraram = new ArrayList<>(
                    agora.keySet().stream().filter(l -> !antes.containsKey(l)).toList());
            for (String linha : List.copyOf(entraram)) {
                Optional<String> assunto = assunto(linha, agora.keySet());
                Optional<String> par = assunto.flatMap(a -> sairam.stream()
                        .filter(s -> assunto(s, antes.keySet()).equals(Optional.of(a)))
                        .findFirst());
                if (par.isPresent()) {
                    mudancas.add(
                            new Mudanca(secao, Tipo.MUDOU, linha, par.get(), antes.get(par.get()), agora.get(linha)));
                    sairam.remove(par.get());
                    entraram.remove(linha);
                }
            }
            entraram.forEach(l -> mudancas.add(new Mudanca(secao, Tipo.NOVO, l, null, null, agora.get(l))));
            sairam.forEach(l -> mudancas.add(new Mudanca(secao, Tipo.SAIU, l, null, antes.get(l), null)));
            agora.forEach((linha, selo) -> {
                SeloDoRelatorio era = antes.get(linha);
                if (era != null && selo != null && era != selo) {
                    mudancas.add(new Mudanca(secao, Tipo.SELO, linha, null, era, selo));
                }
            });
        }
        return mudancas;
    }

    /** Itens e "sem dado" da seção, com o selo (nulo para "sem dado"), na ordem do relatório. */
    private static Map<String, SeloDoRelatorio> linhas(RelatorioDoAdversario r, SecaoDoRelatorio secao) {
        Map<String, SeloDoRelatorio> linhas = new LinkedHashMap<>();
        r.itens().stream().filter(i -> i.secao() == secao).forEach(i -> linhas.put(i.descricao(), i.selo()));
        r.secoes().stream()
                .filter(s -> s.secao() == secao)
                .map(SecaoEscrita::semDado)
                .flatMap(List::stream)
                .forEach(l -> linhas.putIfAbsent(l, null));
        return linhas;
    }

    private static Optional<String> assunto(String linha, java.util.Collection<String> daSecao) {
        int doisPontos = linha.indexOf(':');
        if (doisPontos <= 0) {
            return Optional.empty();
        }
        String assunto = linha.substring(0, doisPontos);
        long iguais = daSecao.stream().filter(l -> l.startsWith(assunto + ":")).count();
        return iguais == 1 ? Optional.of(assunto) : Optional.empty();
    }
}
