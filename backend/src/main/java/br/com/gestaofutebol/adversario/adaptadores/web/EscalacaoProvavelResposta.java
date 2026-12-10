package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.adaptadores.web.DossieDoAdversarioResposta.OrigemResposta;
import br.com.gestaofutebol.adversario.adaptadores.web.FontesDoRelatorioResposta.FatoDeOrigemResposta;
import br.com.gestaofutebol.adversario.aplicacao.EscalacaoProvavelServico.Consulta;
import br.com.gestaofutebol.adversario.dominio.CartoesDoJogador;
import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel;
import br.com.gestaofutebol.adversario.dominio.LinhaDoCampo;
import br.com.gestaofutebol.adversario.dominio.Metrica;
import br.com.gestaofutebol.adversario.dominio.Origem;
import br.com.gestaofutebol.adversario.dominio.StatusProvavel;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Escalação provável do adversário (T029). O que não tem fonte vem nulo, com o motivo em {@code semDado}. */
record EscalacaoProvavelResposta(
        UUID partidaId,
        UUID adversarioId,
        String adversarioNome,

        @Schema(nullable = true, description = "De onde saíram os 11; nulo sem dado")
        EscalacaoProvavel.Base base,

        @Schema(
                types = {"string", "null"},
                description = "Nula quando a fonte não informou: os titulares vêm sem lugar no campo")
        String formacao,

        @Schema(
                types = {"string", "null"},
                description = "Por que não há escalação")
        String semDado,

        List<JogadorProvavelResposta> titulares,
        List<JogadorProvavelResposta> reservas,
        List<JogadorForaResposta> fora,

        @Schema(nullable = true, description = "Diante da última escalação usada")
        ComparacaoComOUltimoJogoResposta ultimoJogo,

        List<OrigemResposta> origens,

        @Schema(description = "Os fatos citados nas origens, com a fonte e o selo")
        List<FatoDeOrigemResposta> fatos) {

    record JogadorProvavelResposta(
            @Schema(
                    types = {"string", "null"},
                    description = "Nulo numa vaga em aberto: o titular está fora e não há dado de quem entra")
            String nome,

            @Schema(nullable = true) LinhaDoCampo posicao,

            @Schema(
                    types = {"number", "null"},
                    description = "Da esquerda (0) à direita (100)")
            Double x,

            @Schema(
                    types = {"number", "null"},
                    description = "Do próprio gol (0) ao do rival (100)")
            Double y,

            @Schema(description = "Da presença dele nesta escalação")
            SeloDoRelatorio selo,

            String rotuloDoSelo,

            @Schema(nullable = true, description = "Nulo quando as fontes não dizem nada sobre ele")
            StatusProvavel status,

            @Schema(nullable = true) SeloDoRelatorio seloDoStatus,

            @Schema(nullable = true) CartoesDoJogadorResposta cartoes,

            @Schema(types = {"string", "null"}) String cartoesSemDado,

            int jogosComoTitular,
            int jogosComEscalacao,
            @Schema(types = {"string", "null"}) String observacao,
            List<OrigemResposta> origens) {

        static JogadorProvavelResposta de(EscalacaoProvavel.JogadorProvavel j) {
            Metrica<CartoesDoJogador> c = j.cartoes();
            return new JogadorProvavelResposta(
                    j.nome(),
                    j.posicao(),
                    j.x(),
                    j.y(),
                    j.selo(),
                    j.selo().rotulo(),
                    j.status(),
                    j.seloDoStatus(),
                    c.temDado()
                            ? new CartoesDoJogadorResposta(
                                    c.valor().amarelosAcumulados(),
                                    c.valor().jogosDeSuspensao(),
                                    c.valor().pendurado())
                            : null,
                    c.semDado(),
                    j.jogosComoTitular(),
                    j.jogosComEscalacao(),
                    j.observacao(),
                    converter(j.origens()));
        }
    }

    record CartoesDoJogadorResposta(int amarelosAcumulados, int jogosDeSuspensao, boolean pendurado) {}

    record JogadorForaResposta(
            String nome,
            StatusProvavel status,
            SeloDoRelatorio selo,
            String rotuloDoSelo,
            boolean titularNoUltimoJogo,
            List<OrigemResposta> origens) {}

    record ComparacaoComOUltimoJogoResposta(
            UUID partidaId,
            Instant dataHora,
            @Schema(types = {"string", "null"}) String formacao,
            List<String> entraram,
            List<String> sairam) {}

    static EscalacaoProvavelResposta de(Consulta consulta) {
        EscalacaoProvavel e = consulta.escalacao();
        EscalacaoProvavel.Comparacao a = e.anterior();
        return new EscalacaoProvavelResposta(
                e.partidaId(),
                e.adversarioId(),
                e.adversarioNome(),
                e.base(),
                e.formacao(),
                e.semDado(),
                e.titulares().stream().map(JogadorProvavelResposta::de).toList(),
                e.reservas().stream().map(JogadorProvavelResposta::de).toList(),
                e.fora().stream()
                        .map(f -> new JogadorForaResposta(
                                f.nome(),
                                f.status(),
                                f.selo(),
                                f.selo().rotulo(),
                                f.titularNoUltimoJogo(),
                                converter(f.origens())))
                        .toList(),
                a == null
                        ? null
                        : new ComparacaoComOUltimoJogoResposta(
                                a.partidaId(), a.dataHora(), a.formacao(), a.entraram(), a.sairam()),
                converter(e.origens()),
                consulta.fatos().stream().map(FatoDeOrigemResposta::de).toList());
    }

    private static List<OrigemResposta> converter(List<Origem> origens) {
        return origens.stream().map(o -> new OrigemResposta(o.tipo(), o.id())).toList();
    }
}
