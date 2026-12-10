package br.com.gestaofutebol.verificacao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AssuntoDoFatoTest {

    private final UUID partida = UUID.randomUUID();
    private final UUID atleta = UUID.randomUUID();
    private final UUID time = UUID.randomUUID();

    @Test
    void resultado_so_tem_assunto_quando_encerrado() {
        var encerrado = Map.of("situacao", "ENCERRADA", "golsMandante", "2", "golsVisitante", "1");
        var andamento = Map.of("situacao", "EM_ANDAMENTO", "golsMandante", "1", "golsVisitante", "0");

        assertThat(AssuntoDoFato.de(TipoDeFato.RESULTADO, encerrado, partida, partida, List.of()))
                .contains(new AssuntoDoFato("partida:" + partida, "2 x 1"));
        assertThat(AssuntoDoFato.de(TipoDeFato.RESULTADO, andamento, partida, partida, List.of()))
                .isEmpty();
    }

    @Test
    void cartao_so_com_cartao_do_sistema() {
        assertThat(AssuntoDoFato.de(TipoDeFato.CARTAO, Map.of("tipo", "AMARELO"), partida, atleta, List.of()))
                .contains(new AssuntoDoFato("cartao:" + atleta, "AMARELO"));
        assertThat(AssuntoDoFato.de(TipoDeFato.CARTAO, Map.of("tipo", "AMARELO"), partida, null, List.of()))
                .isEmpty();
    }

    @Test
    void penalti_e_o_lance_da_partida_pelo_time_e_minuto() {
        var convertido = Map.of("atleta", "Yuri", "resultado", "CONVERTIDO", "minuto", "46");
        assertThat(AssuntoDoFato.de(TipoDeFato.PENALTI, convertido, partida, null, List.of(time)))
                .contains(new AssuntoDoFato("penalti:" + partida + ":time:" + time + ":46", "CONVERTIDO"));
        assertThat(NaturezaDoAssunto.de("penalti:" + partida)).isEqualTo(NaturezaDoAssunto.UNICO);
        assertThat(AssuntoDoFato.de(TipoDeFato.PENALTI, Map.of("resultado", "PERDIDO"), partida, null, List.of(time)))
                .as("sem minuto não há como casar o lance entre fontes")
                .isEmpty();
    }

    @Test
    void disponibilidade_pelo_atleta_ligado_ou_pelo_nome_e_time() {
        assertThat(AssuntoDoFato.de(TipoDeFato.LESAO_INFORMADA, Map.of("atleta", "Diego"), null, atleta, List.of()))
                .contains(new AssuntoDoFato("disponibilidade:atleta:" + atleta, "INDISPONIVEL:LESAO"));
        assertThat(AssuntoDoFato.de(TipoDeFato.RETORNO, Map.of("atleta", "Ruan  Cóstá"), null, null, List.of(time)))
                .contains(new AssuntoDoFato("disponibilidade:nome:ruan costa@time:" + time, AssuntoDoFato.DISPONIVEL));
        assertThat(AssuntoDoFato.de(
                        TipoDeFato.SUSPENSAO, Map.of("atleta", "Ruan", "time", "Real Planalto"), null, null, List.of()))
                .contains(new AssuntoDoFato("disponibilidade:nome:ruan@nome:real planalto", "INDISPONIVEL:SUSPENSAO"));
        assertThat(AssuntoDoFato.de(TipoDeFato.LESAO_INFORMADA, Map.of("time", "X"), null, null, List.of()))
                .isEmpty();
    }

    @Test
    void escalacao_e_tatica_pelo_time_e_pelo_valor_normalizado() {
        assertThat(AssuntoDoFato.de(
                        TipoDeFato.PROVAVEL_ESCALACAO,
                        Map.of("valor", "Lucas; Bruno, Tiago"),
                        null,
                        null,
                        List.of(time)))
                .contains(new AssuntoDoFato("escalacao:time:" + time, "lucas bruno tiago"));
        assertThat(AssuntoDoFato.de(TipoDeFato.MUDANCA_TATICA, Map.of("time", "X"), null, null, List.of()))
                .isEmpty();
    }

    @Test
    void dominio_sem_www_e_selo_do_relatorio() {
        assertThat(Afirmacao.dominioDe("https://www.Jornal.com/a/b")).isEqualTo("jornal.com");
        assertThat(Afirmacao.dominioDe("não é url")).isNull();
        assertThat(SeloDoRelatorio.de(NivelDeConfianca.OFICIAL, SituacaoDoFato.VIGENTE))
                .isEqualTo(SeloDoRelatorio.CONFIRMADO_OFICIAL);
        assertThat(SeloDoRelatorio.de(NivelDeConfianca.CONFIRMADO_POR_VARIAS, SituacaoDoFato.VIGENTE))
                .isEqualTo(SeloDoRelatorio.IMPRENSA);
        assertThat(SeloDoRelatorio.de(NivelDeConfianca.OFICIAL, SituacaoDoFato.EM_CONFLITO))
                .isEqualTo(SeloDoRelatorio.NAO_CONFIRMADO);
    }

    @Test
    void descricao_do_conflito_nao_revela_o_motivo_da_indisponibilidade() {
        String assunto = "disponibilidade:atleta:" + atleta;
        assertThat(DescricaoDoAssunto.dado(assunto, Map.of("atleta", "Diego"))).isEqualTo("situação de Diego");
        assertThat(DescricaoDoAssunto.sentido(assunto, "INDISPONIVEL:LESAO")).isEqualTo("indisponível");
        assertThat(DescricaoDoAssunto.sentido("partida:" + partida, "2 x 1")).isEqualTo("2 x 1");
    }
}
