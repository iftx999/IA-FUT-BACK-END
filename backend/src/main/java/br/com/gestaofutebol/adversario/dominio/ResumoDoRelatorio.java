package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.Afirmacao;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.util.List;

/** Resumo do relatório para a notificação (T026): quanto ele afirma, com que selo, e o que falta. Puro. */
public final class ResumoDoRelatorio {

    private ResumoDoRelatorio() {}

    public static String de(RelatorioDoAdversario r) {
        List<Afirmacao> afirmacoes =
                r.secoes().stream().flatMap(s -> s.afirmacoes().stream()).toList();
        long secoes = r.secoes().stream().filter(s -> !s.afirmacoes().isEmpty()).count();
        long oficiais = afirmacoes.stream()
                .filter(a -> a.selo() == SeloDoRelatorio.CONFIRMADO_OFICIAL)
                .count();
        long semDado = r.secoes().stream().mapToLong(s -> s.semDado().size()).sum();
        StringBuilder texto = new StringBuilder();
        if (afirmacoes.isEmpty()) {
            texto.append("Nenhuma afirmação: as fontes ainda não trouxeram dado do adversário");
        } else {
            texto.append(plural(afirmacoes.size(), "afirmação", "afirmações"))
                    .append(" em ")
                    .append(plural(secoes, "seção", "seções"))
                    .append(" (")
                    .append(plural(oficiais, "confirmada oficialmente", "confirmadas oficialmente"))
                    .append(')');
        }
        if (semDado > 0) {
            texto.append("; ").append(plural(semDado, "ponto sem dado", "pontos sem dado"));
        }
        return texto.append('.').toString();
    }

    private static String plural(long n, String um, String varios) {
        return n + " " + (n == 1 ? um : varios);
    }
}
