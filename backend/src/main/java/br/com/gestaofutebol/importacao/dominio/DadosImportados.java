package br.com.gestaofutebol.importacao.dominio;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Formato padrão da importação (docs/03-coleta-e-verificacao.md): o que cada {@link LeitorDeDados}
 * extrai da resposta original da fonte. Ids são os da fonte. Validado inteiro antes de qualquer
 * gravação: dado incompleto recusa a coleta toda, nunca entra pela metade.
 *
 * @param classificacao classificação oficial da competição, se a fonte traz (T015); vazia se não traz
 */
public record DadosImportados(Competicao competicao, List<Partida> partidas, List<LinhaDaClassificacao> classificacao) {

    /** Sem classificação oficial. */
    public DadosImportados(Competicao competicao, List<Partida> partidas) {
        this(competicao, partidas, null);
    }

    public enum Situacao {
        AGENDADA,
        EM_ANDAMENTO,
        ENCERRADA,
        ADIADA
    }

    public enum TipoDeCartao {
        AMARELO,
        VERMELHO
    }

    public record Competicao(String id, String nome, int temporada) {}

    public record Time(String id, String nome) {}

    /** {@code id} do atleta é opcional (algumas fontes só dão o nome). */
    public record Atleta(String id, String nome) {}

    public record Placar(int mandante, int visitante) {}

    /** {@code time}: id na fonte do time do atleta. */
    public record Cartao(String id, Atleta atleta, String time, TipoDeCartao tipo, Integer minuto) {}

    /** Linha da classificação oficial, como a fonte publica. */
    public record LinhaDaClassificacao(Time time, int posicao, int pontos, int jogos) {}

    public record Partida(
            String id,
            int rodada,
            Instant dataHora,
            Situacao situacao,
            Time mandante,
            Time visitante,
            Placar placar,
            List<Cartao> cartoes,
            List<Penalti> penaltis,
            List<Escalacao> escalacoes) {

        /** Fonte que não entrega os pênaltis nem as escalações (o formato padrão antes da T027). */
        public Partida(
                String id,
                int rodada,
                Instant dataHora,
                Situacao situacao,
                Time mandante,
                Time visitante,
                Placar placar,
                List<Cartao> cartoes) {
            this(id, rodada, dataHora, situacao, mandante, visitante, placar, cartoes, null, null);
        }
    }

    /**
     * Cobrança de pênalti durante o jogo (T027). Disputa por pênaltis não entra: não é bola parada do
     * jogo. {@code time}: id na fonte do time do cobrador.
     */
    public record Penalti(String id, Atleta atleta, String time, boolean convertido, Integer minuto) {}

    /**
     * Escalação que o time usou no jogo (T029). {@code time}: id na fonte. {@code formacao} é opcional: nem
     * todo jogo tem a formação publicada. Sem os 11 titulares, o leitor não entrega a escalação.
     */
    public record Escalacao(String time, String formacao, List<Escalado> titulares, List<String> reservas) {}

    /** {@code linha} e {@code coluna}: lugar na grade da fonte (linha 1 é o goleiro; coluna 1, a esquerda). */
    public record Escalado(String nome, PosicaoNoJogo posicao, Integer linha, Integer coluna) {}

    public enum PosicaoNoJogo {
        GOLEIRO,
        DEFESA,
        MEIO,
        ATAQUE
    }

    public static final int TITULARES = 11;

    public DadosImportados {
        exigir(competicao != null, "competição ausente");
        exigirTexto(competicao.id(), "id da competição");
        exigirTexto(competicao.nome(), "nome da competição");
        exigir(competicao.temporada() >= 1900 && competicao.temporada() <= 2100, "temporada inválida");
        exigir(partidas != null, "lista de partidas ausente");
        partidas = List.copyOf(partidas);
        Set<String> idsDePartida = new HashSet<>();
        Set<String> idsDeCartao = new HashSet<>();
        Set<String> idsDePenalti = new HashSet<>();
        for (Partida p : partidas) {
            exigir(p != null, "partida vazia");
            exigirTexto(p.id(), "id da partida");
            exigir(idsDePartida.add(p.id()), "partida repetida: " + p.id());
            String onde = " (partida " + p.id() + ")";
            exigir(p.rodada() >= 1 && p.rodada() <= 99, "rodada inválida" + onde);
            exigir(p.dataHora() != null, "data ausente" + onde);
            exigir(p.situacao() != null, "situação ausente" + onde);
            exigirTime(p.mandante(), onde);
            exigirTime(p.visitante(), onde);
            exigir(!p.mandante().id().equals(p.visitante().id()), "mandante igual ao visitante" + onde);
            boolean comPlacar = p.situacao() == Situacao.ENCERRADA || p.situacao() == Situacao.EM_ANDAMENTO;
            exigir(!comPlacar || p.placar() != null, "placar ausente" + onde);
            exigir(comPlacar || p.placar() == null, "placar em partida que não começou" + onde);
            if (p.placar() != null) {
                exigir(p.placar().mandante() >= 0 && p.placar().visitante() >= 0, "placar negativo" + onde);
            }
            for (Cartao c : p.cartoes() == null ? List.<Cartao>of() : p.cartoes()) {
                exigir(c != null, "cartão vazio" + onde);
                exigirTexto(c.id(), "id do cartão" + onde);
                exigir(idsDeCartao.add(c.id()), "cartão repetido: " + c.id());
                exigir(c.atleta() != null, "atleta do cartão ausente" + onde);
                exigirTexto(c.atleta().nome(), "nome do atleta do cartão" + onde);
                exigir(c.tipo() != null, "tipo do cartão ausente" + onde);
                exigir(
                        c.time() != null
                                && (c.time().equals(p.mandante().id())
                                        || c.time().equals(p.visitante().id())),
                        "time do cartão não joga a partida" + onde);
                exigir(c.minuto() == null || (c.minuto() >= 0 && c.minuto() <= 150), "minuto inválido" + onde);
            }
            for (Penalti c : penaltisDe(p)) {
                exigir(c != null, "pênalti vazio" + onde);
                exigirTexto(c.id(), "id do pênalti" + onde);
                exigir(idsDePenalti.add(c.id()), "pênalti repetido: " + c.id());
                exigir(c.atleta() != null, "cobrador do pênalti ausente" + onde);
                exigirTexto(c.atleta().nome(), "nome do cobrador do pênalti" + onde);
                exigir(
                        c.time() != null
                                && (c.time().equals(p.mandante().id())
                                        || c.time().equals(p.visitante().id())),
                        "time do cobrador não joga a partida" + onde);
                exigir(c.minuto() == null || (c.minuto() >= 0 && c.minuto() <= 150), "minuto inválido" + onde);
            }
            Set<String> timesEscalados = new HashSet<>();
            for (Escalacao e : escalacoesDe(p)) {
                exigir(e != null, "escalação vazia" + onde);
                exigir(
                        e.time() != null
                                && (e.time().equals(p.mandante().id())
                                        || e.time().equals(p.visitante().id())),
                        "time da escalação não joga a partida" + onde);
                exigir(timesEscalados.add(e.time()), "escalação repetida do time " + e.time() + onde);
                exigir(
                        e.titulares() != null && e.titulares().size() == TITULARES,
                        "escalação sem os " + TITULARES + " titulares" + onde);
                e.titulares().forEach(t -> exigirTexto(t == null ? null : t.nome(), "nome do titular" + onde));
            }
        }
        classificacao = classificacao == null ? List.of() : List.copyOf(classificacao);
        Set<String> timesNaTabela = new HashSet<>();
        Set<Integer> posicoes = new HashSet<>();
        for (LinhaDaClassificacao l : classificacao) {
            exigir(l != null, "linha vazia na classificação");
            String onde = " (classificação)";
            exigirTime(l.time(), onde);
            exigir(
                    timesNaTabela.add(l.time().id()),
                    "time repetido na classificação: " + l.time().id());
            exigir(l.posicao() >= 1 && l.posicao() <= 99, "posição inválida" + onde);
            exigir(posicoes.add(l.posicao()), "posição repetida na classificação: " + l.posicao());
            exigir(l.pontos() >= 0 && l.jogos() >= 0, "pontos ou jogos negativos" + onde);
        }
    }

    private static void exigirTime(Time t, String onde) {
        exigir(t != null, "time ausente" + onde);
        exigirTexto(t.id(), "id do time" + onde);
        exigirTexto(t.nome(), "nome do time" + onde);
    }

    private static void exigirTexto(String s, String campo) {
        exigir(s != null && !s.isBlank(), campo + " ausente");
    }

    private static void exigir(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new DadosInvalidosException(mensagem);
        }
    }

    public static List<Penalti> penaltisDe(Partida p) {
        return p.penaltis() == null ? List.of() : p.penaltis();
    }

    public static List<Escalacao> escalacoesDe(Partida p) {
        return p.escalacoes() == null ? List.of() : p.escalacoes();
    }

    public static List<Cartao> cartoesDe(Partida p) {
        return p.cartoes() == null ? List.of() : p.cartoes();
    }
}
