package br.com.gestaofutebol.adversario.dominio;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lê a provável escalação escrita pela imprensa (T029): "4-3-3: Rossi; Varela, Léo Ortiz, Léo Pereira e
 * Ayrton Lucas; ...". Puro e conservador: só devolve os nomes que reconhece e nunca completa os que faltam.
 * "Plata ou Bruno Henrique" ocupa um lugar só, como a fonte escreveu.
 *
 * @param formacao nula se o texto não diz
 * @param nomes na ordem do texto
 * @param grupos quantos nomes em cada linha separada por ponto e vírgula
 */
public record LeituraDeEscalacao(String formacao, List<String> nomes, List<Integer> grupos) {

    private static final Pattern PARENTESES = Pattern.compile("\\([^)]*\\)|\\[[^]]*]");
    private static final Pattern TECNICO =
            Pattern.compile("(?iu)[.,;\\s]*\\b(t[ée]cnico|treinador|t[ée]c\\.)(?=[\\s:]).*$", Pattern.DOTALL);
    private static final Pattern FORMACAO = Pattern.compile("[1-6](?:\\s*-\\s*[1-6]){2,4}");
    private static final Pattern NOME =
            Pattern.compile("\\p{Lu}[\\p{L}.'’-]*(?: (?:(?:d[aeo]s?|del|la|von|van|ou) )*\\p{Lu}[\\p{L}.'’-]*){0,5}");
    private static final Pattern NOME_NO_FIM = Pattern.compile("(?:^|.*\\s)com (" + NOME.pattern() + ")$");
    private static final int NOME_MAXIMO = 60;

    public LeituraDeEscalacao {
        nomes = List.copyOf(nomes);
        grupos = List.copyOf(grupos);
    }

    public static LeituraDeEscalacao ler(String texto) {
        if (texto == null || texto.isBlank()) {
            return new LeituraDeEscalacao(null, List.of(), List.of());
        }
        String formacao = CalculoDoDossie.formacao(texto);
        String t = PARENTESES.matcher(texto).replaceAll(" ");
        t = TECNICO.matcher(t).replaceFirst("");
        t = FORMACAO.matcher(t).replaceAll(" ");
        int doisPontos = t.lastIndexOf(':');
        if (doisPontos >= 0) {
            t = t.substring(doisPontos + 1);
        }
        List<String> nomes = new ArrayList<>();
        List<Integer> grupos = new ArrayList<>();
        for (String grupo : t.split(";")) {
            int antes = nomes.size();
            for (String pedaco : grupo.split(",|(?<=\\s)e(?=\\s\\p{Lu})")) {
                String nome = limpar(pedaco);
                if (NOME.matcher(nome).matches() && nome.length() <= NOME_MAXIMO) {
                    nomes.add(nome);
                    continue;
                }
                Matcher noFim = NOME_NO_FIM.matcher(nome);
                if (noFim.matches()) {
                    nomes.add(noFim.group(1));
                }
            }
            if (nomes.size() > antes) {
                grupos.add(nomes.size() - antes);
            }
        }
        return new LeituraDeEscalacao(formacao, nomes, grupos);
    }

    public boolean completa() {
        return nomes.size() == DesenhoDaFormacao.TITULARES;
    }

    /**
     * Formação para desenhar a escalação completa: a do texto; senão, a mais usada pelo time, se os grupos
     * couberem nela; senão, a que os próprios grupos formam. Nula quando nada serve.
     */
    String formacaoPara(String maisUsada) {
        if (!completa()) {
            return null;
        }
        if (formacao != null) {
            return DesenhoDaFormacao.cabe(formacao, grupos) ? formacao : null;
        }
        if (grupos.size() < 3 || grupos.getFirst() != 1) {
            return null; // sem separar as linhas, não dá para saber quem joga onde
        }
        if (maisUsada != null && DesenhoDaFormacao.cabe(maisUsada, grupos)) {
            return maisUsada;
        }
        String dosGrupos = String.join(
                "-",
                grupos.subList(1, grupos.size()).stream().map(String::valueOf).toList());
        return DesenhoDaFormacao.desenha(dosGrupos) ? dosGrupos : null;
    }

    private static String limpar(String s) {
        return s.replaceAll("\\s+", " ").replaceAll("^[\\s.]+|[\\s.]+$", "");
    }
}
