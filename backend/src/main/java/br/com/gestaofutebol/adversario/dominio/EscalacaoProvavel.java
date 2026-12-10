package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Escalação provável do adversário de uma partida (T029). Calculada na consulta, nunca estimada: sem
 * escalação nas fontes, {@code semDado} diz por quê e não há titulares.
 *
 * @param base de onde saíram os 11; nula sem dado
 * @param formacao nula quando a fonte não informou: aí os titulares não têm lugar no campo
 * @param titulares do goleiro ao ataque; jogador sem nome é vaga em aberto (o titular está fora e não há
 *     dado de quem o substitui)
 * @param fora lesionados e suspensos do adversário segundo as fontes
 * @param anterior a última escalação usada, para comparar; nula se não houver
 */
public record EscalacaoProvavel(
        UUID partidaId,
        UUID adversarioId,
        String adversarioNome,
        Base base,
        String formacao,
        String semDado,
        List<JogadorProvavel> titulares,
        List<JogadorProvavel> reservas,
        List<JogadorFora> fora,
        Comparacao anterior,
        List<Origem> origens) {

    /** De onde saíram os 11 titulares. */
    public enum Base {
        /** O jogo já tem a escalação publicada pela fonte. */
        JOGO,
        /** Provável escalação completa informada por uma fonte depois do último jogo. */
        FONTES,
        /** Última escalação na formação mais usada, sem quem está fora. */
        HISTORICO
    }

    /**
     * @param nome nulo numa vaga em aberto
     * @param x lugar no campo; nulo sem formação
     * @param selo da presença dele na escalação: o mais forte entre as fontes que o apontam para este jogo
     * @param status nulo quando as fontes não dizem nada sobre ele
     * @param seloDoStatus nulo sem status
     * @param jogosComoTitular vezes titular entre as últimas {@code jogosComEscalacao} escalações
     * @param observacao frase do sistema (quem ele substitui, por que é incerto); nula se não houver
     * @param substitui titular que está fora e de quem é a vaga; nulo se ele não entra no lugar de ninguém
     */
    public record JogadorProvavel(
            String nome,
            LinhaDoCampo posicao,
            Double x,
            Double y,
            SeloDoRelatorio selo,
            StatusProvavel status,
            SeloDoRelatorio seloDoStatus,
            Metrica<CartoesDoJogador> cartoes,
            int jogosComoTitular,
            int jogosComEscalacao,
            String observacao,
            String substitui,
            List<Origem> origens) {}

    /** @param titularNoUltimoJogo estava entre os titulares da última escalação usada */
    public record JogadorFora(
            String nome,
            StatusProvavel status,
            SeloDoRelatorio selo,
            boolean titularNoUltimoJogo,
            List<Origem> origens) {}

    /** Diante da última escalação usada pelo adversário. */
    public record Comparacao(
            UUID partidaId, Instant dataHora, String formacao, List<String> entraram, List<String> sairam) {}

    public EscalacaoProvavel {
        titulares = List.copyOf(titulares);
        reservas = List.copyOf(reservas);
        fora = List.copyOf(fora);
        origens = List.copyOf(origens);
        if ((semDado == null) == titulares.isEmpty()) {
            throw new IllegalArgumentException("a escalação tem titulares ou o motivo de não ter, nunca os dois");
        }
    }

    public boolean temDado() {
        return semDado == null;
    }

    /** Tudo o que a escalação cita: a base, cada jogador (cartões inclusive) e quem está fora. */
    public List<Origem> todasAsOrigens() {
        return Stream.of(
                        origens.stream(),
                        Stream.concat(titulares.stream(), reservas.stream())
                                .flatMap(j -> Stream.concat(j.origens().stream(), j.cartoes().origens().stream())),
                        fora.stream().flatMap(f -> f.origens().stream()))
                .flatMap(o -> o)
                .distinct()
                .toList();
    }

    /** O que interessa comparar entre dois cálculos: a formação e quem joga. */
    public Resumo resumo() {
        return new Resumo(
                formacao,
                titulares.stream()
                        .map(JogadorProvavel::nome)
                        .filter(n -> n != null)
                        .toList());
    }

    /** Formação e nomes dos titulares de um cálculo, guardados para saber se mudou. */
    public record Resumo(String formacao, List<String> titulares) {

        public Resumo {
            titulares = List.copyOf(titulares);
        }

        public Mudanca desde(Resumo antes) {
            boolean outraFormacao = formacao != null && antes.formacao() != null && !formacao.equals(antes.formacao());
            return new Mudanca(
                    ausentes(titulares, antes.titulares()),
                    ausentes(antes.titulares(), titulares),
                    outraFormacao ? antes.formacao() : null,
                    outraFormacao ? formacao : null);
        }
    }

    /** {@code formacaoAntes} e {@code formacaoAgora} só quando a formação mudou. */
    public record Mudanca(List<String> entraram, List<String> sairam, String formacaoAntes, String formacaoAgora) {

        public boolean houve() {
            return !entraram.isEmpty() || !sairam.isEmpty() || formacaoAgora != null;
        }
    }

    /** Nomes de {@code a} que não estão em {@code b}, mesmo escritos de outro jeito. */
    static List<String> ausentes(List<String> a, List<String> b) {
        return a.stream().filter(n -> NomeDeJogador.achar(n, b).isEmpty()).toList();
    }
}
