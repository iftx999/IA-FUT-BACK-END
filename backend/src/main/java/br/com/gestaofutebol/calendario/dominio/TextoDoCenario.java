package br.com.gestaofutebol.calendario.dominio;

import br.com.gestaofutebol.calendario.dominio.CenarioDaTabela.Meta;
import br.com.gestaofutebol.calendario.dominio.CenarioDaTabela.MetaAvaliada;
import br.com.gestaofutebol.calendario.dominio.CenarioDaTabela.Passo;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Resultado;
import br.com.gestaofutebol.calendario.dominio.FaixaDePosicoes.Situacao;
import java.util.ArrayList;
import java.util.List;

/**
 * Transforma o cenário calculado em frases (T033). Elas são a única coisa que o LLM recebe: todo número e toda
 * certeza da explicação precisam estar aqui.
 */
public final class TextoDoCenario {

    public record Item(String id, String descricao) {}

    /** @param proximos nomes dos próximos adversários, na ordem dos jogos */
    public record Situando(
            String time, int posicao, int pontos, int jogosRestantes, int pontosMaximos, List<String> proximos) {}

    private TextoDoCenario() {}

    public static List<Item> itens(Situando s, CenarioDaTabela cenario, boolean calendarioConferido) {
        List<Item> itens = new ArrayList<>();
        itens.add(new Item(
                "c1",
                "%s está em %dº lugar, com %s e %s por fazer. Pode chegar a no máximo %s."
                        .formatted(
                                s.time(),
                                s.posicao(),
                                pontos(s.pontos()),
                                s.jogosRestantes() == 1 ? "1 jogo" : s.jogosRestantes() + " jogos",
                                pontos(s.pontosMaximos()))));
        itens.add(new Item("c2", "Posição final: " + faixa(cenario.posicaoFinal()) + "."));
        int n = 1;
        for (MetaAvaliada m : cenario.metas()) {
            itens.add(new Item("m" + n++, descrever(m)));
        }
        n = 1;
        for (Passo p : cenario.passos()) {
            itens.add(new Item("j" + n++, descrever(p, cenario.metas(), s.proximos())));
        }
        if (!calendarioConferido) {
            itens.add(new Item(
                    "a1", "Aviso: o cálculo considera só os jogos cadastrados, e o calendário pode estar incompleto."));
        }
        return List.copyOf(itens);
    }

    private static String descrever(MetaAvaliada m) {
        StringBuilder texto = new StringBuilder(nome(m.meta()) + ": " + rotulo(m.situacao()) + ".");
        if (m.situacao() == Situacao.POSSIVEL || m.situacao() == Situacao.INDEFINIDO) {
            m.pontos()
                    .garantemAPartirDe()
                    .ifPresentOrElse(
                            p -> texto.append(" Com " + pontos(p) + " ou mais, fica garantido."),
                            () -> texto.append(" Depende também dos resultados dos outros times."));
            m.pontos()
                    .semChanceAbaixoDe()
                    .ifPresent(p -> texto.append(" Com menos de " + pontos(p) + ", fica impossível."));
        }
        return texto.toString();
    }

    private static String descrever(Passo p, List<MetaAvaliada> metas, List<String> proximos) {
        Resultado r = p.resultados().getFirst();
        String verbo = switch (r) {
            case VITORIA -> "vencer";
            case EMPATE -> "empatar";
            case DERROTA -> "perder";
        };
        String quais = p.resultados().size() == 1
                ? (r == Resultado.EMPATE ? "o próximo jogo, com " : "o próximo jogo, contra ") + proximos.getFirst()
                : "os 2 próximos jogos, contra " + proximos.get(0) + " e " + proximos.get(1);
        StringBuilder texto = new StringBuilder("Se %s %s: fica com %s. Posição final: %s."
                .formatted(verbo, quais, pontos(p.pontos()), faixa(p.posicaoFinal())));
        for (int i = 0; i < metas.size(); i++) {
            texto.append(' ')
                    .append(nome(metas.get(i).meta()))
                    .append(": ")
                    .append(rotulo(p.situacoes().get(i)))
                    .append('.');
        }
        return texto.toString();
    }

    public static String nome(Meta meta) {
        return meta.tipo() == Meta.Tipo.ALCANCAR
                ? "Terminar na zona " + meta.zona().nome() + " ou acima (até o " + meta.limite() + "º lugar)"
                : "Ficar fora da zona " + meta.zona().nome() + " (até o " + meta.limite() + "º lugar)";
    }

    private static String rotulo(Situacao s) {
        return switch (s) {
            case GARANTIDO -> "já garantido";
            case POSSIVEL -> "ainda possível";
            case IMPOSSIVEL -> "já impossível";
            case INDEFINIDO -> "o cálculo não chegou a uma conclusão";
        };
    }

    private static String faixa(FaixaDePosicoes f) {
        String de = f.melhorEncontrada() == f.piorEncontrada()
                ? f.melhorEncontrada() + "º lugar"
                : "do " + f.melhorEncontrada() + "º ao " + f.piorEncontrada() + "º lugar";
        return f.exata() ? de : de + ", pelo que foi conferido (o cálculo não provou os extremos)";
    }

    private static String pontos(int p) {
        return p == 1 ? "1 ponto" : p + " pontos";
    }
}
