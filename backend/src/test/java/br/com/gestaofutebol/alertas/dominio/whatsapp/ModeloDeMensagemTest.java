package br.com.gestaofutebol.alertas.dominio.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.alertas.dominio.Fato;
import br.com.gestaofutebol.alertas.dominio.Notificacao;
import br.com.gestaofutebol.alertas.dominio.Prioridade;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Textos do WhatsApp: todo alerta tem modelo, nenhum traz dado clínico, e o documento está em dia. */
class ModeloDeMensagemTest {

    private static final List<String> CLINICOS = List.of(
            "lesão",
            "lesao",
            "lesionad",
            "diagn",
            "tratamento",
            "exame",
            "cirurgi",
            "muscular",
            "estiramento",
            "fratura",
            "ligamento",
            "protocolo",
            "médic",
            "clínic",
            "dor ");

    @ParameterizedTest
    @EnumSource(TipoAlerta.class)
    void todoAlertaTemModeloMenosODoProprioLimite(TipoAlerta tipo) {
        assertThat(ModeloDeMensagem.de(tipo).isPresent()).isEqualTo(tipo != TipoAlerta.LIMITE_WHATSAPP);
    }

    @ParameterizedTest
    @EnumSource(ModeloDeMensagem.class)
    void textoSemDadoClinicoEDentroDasRegrasDoProvedor(ModeloDeMensagem modelo) {
        assertThat(CLINICOS).noneMatch(modelo.texto().toLowerCase(Locale.ROOT)::contains);
        // O provedor recusa modelo que começa ou termina com variável, ou com texto acima de 1024.
        assertThat(modelo.texto()).doesNotStartWith("{{").doesNotEndWith("}}").hasSizeLessThan(1024);
        assertThat(modelo.texto()).endsWith("responda SAIR.");
        assertThat(modelo.nome()).matches("gf_[a-z_]+");
    }

    @Test
    void alertaDeLesaoChegaSoComDisponibilidadeEPrevisao() {
        Fato lesao = new Fato.LesaoRegistrada(
                UUID.randomUUID(), UUID.randomUUID(), "Caio", LocalDate.of(2026, 12, 20), UUID.randomUUID());
        assertThat(ModeloDeMensagem.LESAO.renderizar(notificacao(lesao)))
                .isEqualTo("Gestão de Futebol. Disponibilidade do elenco: Caio está indisponível. Previsão de retorno:"
                        + " 20/12/2026. Para parar de receber, responda SAIR.");
    }

    @Test
    void relatorioAtualizadoNaoLevaAsMudancasELevaOLink() {
        UUID partida = UUID.randomUUID();
        UUID relatorio = UUID.randomUUID();
        Notificacao n = notificacao(new Fato.RelatorioAtualizado(
                UUID.randomUUID(), relatorio, partida, "Rival", "A x B", 2, List.of("Lesões, novo: Caio lesionado")));
        assertThat(ModeloDeMensagem.RELATORIO_ATUALIZADO.renderizar(n))
                .contains("Relatório atualizado: Rival (versão 2)")
                .doesNotContain("Caio");
        assertThat(ModeloDeMensagem.botao(n))
                .isEqualTo("calendario/partidas/" + partida + "/relatorio?versao=" + relatorio);
    }

    @Test
    void motivoDaFadigaEErroDaColetaFicamNoApp() {
        UUID id = UUID.randomUUID();
        assertThat(ModeloDeMensagem.FADIGA.parametros(
                        notificacao(new Fato.FadigaElevada(id, id, "Caio", true, List.of("270 min em 7 dias"), id))))
                .containsExactly("Caio está com fadiga alta");
        assertThat(ModeloDeMensagem.FALHA_DE_COLETA.parametros(
                        notificacao(new Fato.FalhaDeColeta(id, id, "Fonte", 1, "erro interno", id))))
                .containsExactly("A coleta da fonte Fonte está falhando");
    }

    @Test
    void parametroSemQuebraDeLinhaECortado() {
        UUID id = UUID.randomUUID();
        Notificacao n = notificacao(new Fato.EscalacaoDoAdversarioMudou(
                id, id, 1, "Rival", "A x B\n", List.of("Nome ".repeat(90)), List.of(), null, null));
        String mensagem = ModeloDeMensagem.ESCALACAO.parametros(n).get(1);
        assertThat(mensagem).hasSize(ModeloDeMensagem.PARAMETRO_MAXIMO).doesNotContain("\n", "  ");
    }

    /** O documento é o que se cadastra no provedor: texto diferente faria a mensagem ser recusada. */
    @ParameterizedTest
    @EnumSource(ModeloDeMensagem.class)
    void documentoDosModelosEstaEmDia(ModeloDeMensagem modelo) throws IOException {
        String documento = Files.readString(Path.of("..", "docs", "whatsapp-modelos.md"));
        assertThat(documento).contains("| `" + modelo.nome() + "` | " + modelo.texto() + " |");
    }

    private static Notificacao notificacao(Fato f) {
        return new Notificacao(
                UUID.randomUUID(),
                f.clubeId(),
                UUID.randomUUID(),
                f.tipo(),
                Prioridade.ATENCAO,
                f.atletaId(),
                f.chave(),
                f.titulo(),
                f.mensagem(),
                f.link(),
                true,
                Instant.EPOCH,
                null,
                null,
                null);
    }
}
