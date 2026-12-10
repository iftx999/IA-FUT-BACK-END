package br.com.gestaofutebol.alertas.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.alertas.dominio.PreferenciasDoUsuario.Canais;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MotorDeAlertasTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    /** 23h em Brasília. */
    private static final Instant AGORA = Instant.parse("2026-12-08T02:00:00Z");

    private static final UUID CLUBE = UUID.randomUUID();
    private static final UUID ATLETA = UUID.randomUUID();
    private final MotorDeAlertas motor = new MotorDeAlertas(FUSO);

    private static final Map<Perfil, Destinatario> UM_POR_PERFIL = Arrays.stream(Perfil.values())
            .collect(Collectors.toMap(p -> p, p -> new Destinatario(UUID.randomUUID(), p)));

    static Fato fato(TipoAlerta tipo) {
        UUID id = UUID.randomUUID();
        return switch (tipo) {
            case PENDURADO -> new Fato.AtletaPendurado(CLUBE, ATLETA, "Caio", "Série A", id);
            case SUSPENSAO -> new Fato.SuspensaoConfirmada(CLUBE, ATLETA, "Caio", "Série A", 1, id);
            case LESAO -> new Fato.LesaoRegistrada(CLUBE, ATLETA, "Caio", LocalDate.of(2026, 12, 20), id);
            case RETORNO -> new Fato.RetornoDeLesao(CLUBE, ATLETA, "Caio", true, null, id);
            case FADIGA -> new Fato.FadigaElevada(CLUBE, ATLETA, "Caio", true, List.of("3 jogos em 7 dias"), id);
            case FALHA_DE_COLETA -> new Fato.FalhaDeColeta(CLUBE, UUID.randomUUID(), "Fonte", 1, "fora do ar", id);
            case FONTES_EM_CONFLITO ->
                new Fato.FontesEmConflito(CLUBE, id, "A x B", "placar", List.of("Fonte A: 1x0", "Fonte B: 2x0"));
            case RELATORIO_PRONTO ->
                new Fato.RelatorioPronto(
                        CLUBE, id, UUID.randomUUID(), "Rival", "A x B · 10/06/2026 16:00", "1 afirmação.");
            case RELATORIO_ATUALIZADO ->
                new Fato.RelatorioAtualizado(
                        CLUBE,
                        id,
                        UUID.randomUUID(),
                        "Rival",
                        "A x B · 10/06/2026 16:00",
                        2,
                        List.of("Lesões, novo: X"));
            case ESCALACAO ->
                new Fato.EscalacaoDoAdversarioMudou(
                        CLUBE, id, 2, "Rival", "A x B · 10/06/2026 16:00", List.of("X"), List.of("Y"), null, null);
            case RELATORIO_AUTOMATICO ->
                new Fato.PendenciaNoRelatorioAutomatico(CLUBE, id, "SEM_PROXIMO_JOGO", "Aguardando", "Sem jogo.");
            case LIMITE_WHATSAPP -> new Fato.LimiteDoWhatsapp(CLUBE, LocalDate.of(2026, 12, 10), true, 200, 200);
        };
    }

    static Stream<Arguments> tabelaDaTarefa() {
        return Stream.of(
                Arguments.of(TipoAlerta.PENDURADO, Set.of(Perfil.COMISSAO_TECNICA, Perfil.GESTOR), Prioridade.ATENCAO),
                Arguments.of(TipoAlerta.SUSPENSAO, Set.of(Perfil.COMISSAO_TECNICA, Perfil.GESTOR), Prioridade.CRITICO),
                Arguments.of(TipoAlerta.LESAO, Set.of(Perfil.MEDICO, Perfil.COMISSAO_TECNICA), Prioridade.CRITICO),
                Arguments.of(
                        TipoAlerta.RETORNO, Set.of(Perfil.MEDICO, Perfil.COMISSAO_TECNICA), Prioridade.INFORMATIVO),
                Arguments.of(
                        TipoAlerta.FADIGA,
                        Set.of(Perfil.PREPARACAO_FISICA, Perfil.COMISSAO_TECNICA),
                        Prioridade.ATENCAO),
                Arguments.of(TipoAlerta.FALHA_DE_COLETA, Set.of(Perfil.ANALISTA), Prioridade.ATENCAO),
                Arguments.of(TipoAlerta.FONTES_EM_CONFLITO, Set.of(Perfil.ANALISTA), Prioridade.ATENCAO),
                // T026
                Arguments.of(
                        TipoAlerta.RELATORIO_PRONTO,
                        Set.of(Perfil.COMISSAO_TECNICA, Perfil.GESTOR),
                        Prioridade.INFORMATIVO),
                Arguments.of(
                        TipoAlerta.RELATORIO_ATUALIZADO,
                        Set.of(Perfil.COMISSAO_TECNICA, Perfil.GESTOR),
                        Prioridade.INFORMATIVO),
                Arguments.of(TipoAlerta.ESCALACAO, Set.of(Perfil.COMISSAO_TECNICA), Prioridade.ATENCAO),
                Arguments.of(TipoAlerta.RELATORIO_AUTOMATICO, Set.of(Perfil.ANALISTA), Prioridade.ATENCAO),
                Arguments.of(TipoAlerta.LIMITE_WHATSAPP, Set.of(Perfil.GESTOR), Prioridade.ATENCAO));
    }

    @ParameterizedTest(name = "{0} vai para {1} com prioridade {2}")
    @MethodSource("tabelaDaTarefa")
    void gatilhoDestinatarioEPrioridade(TipoAlerta tipo, Set<Perfil> perfis, Prioridade prioridade) {
        List<Notificacao> geradas = motor.gerar(
                fato(tipo),
                RegraAlerta.padrao(CLUBE, tipo),
                List.copyOf(UM_POR_PERFIL.values()),
                Map.of(),
                Set.of(),
                true,
                Set.of(),
                AGORA);
        Set<UUID> esperados =
                perfis.stream().map(p -> UM_POR_PERFIL.get(p).usuarioId()).collect(Collectors.toSet());
        assertThat(geradas).extracting(Notificacao::usuarioId).containsExactlyInAnyOrderElementsOf(esperados);
        assertThat(geradas).allSatisfy(n -> {
            assertThat(n.prioridade()).isEqualTo(prioridade);
            assertThat(n.tipo()).isEqualTo(tipo);
            assertThat(n.painel()).isTrue();
            assertThat(n.emailEnviarEm()).isEqualTo(AGORA);
        });
    }

    @Test
    void naoRepeteParaQuemJaRecebeuOFato() {
        Destinatario gestor = UM_POR_PERFIL.get(Perfil.GESTOR);
        Destinatario comissao = UM_POR_PERFIL.get(Perfil.COMISSAO_TECNICA);
        List<Notificacao> geradas = motor.gerar(
                fato(TipoAlerta.PENDURADO),
                RegraAlerta.padrao(CLUBE, TipoAlerta.PENDURADO),
                List.of(gestor, comissao),
                Map.of(),
                Set.of(gestor.usuarioId()),
                true,
                Set.of(),
                AGORA);
        assertThat(geradas).extracting(Notificacao::usuarioId).containsExactly(comissao.usuarioId());
    }

    @Test
    void respeitaOsCanaisEscolhidos() {
        Destinatario gestor = UM_POR_PERFIL.get(Perfil.GESTOR);
        Destinatario comissao = UM_POR_PERFIL.get(Perfil.COMISSAO_TECNICA);
        Map<UUID, PreferenciasDoUsuario> prefs = Map.of(
                gestor.usuarioId(),
                new PreferenciasDoUsuario(
                        gestor.usuarioId(), Map.of(TipoAlerta.PENDURADO, new Canais(false, false)), Optional.empty()),
                comissao.usuarioId(),
                new PreferenciasDoUsuario(
                        comissao.usuarioId(), Map.of(TipoAlerta.PENDURADO, new Canais(true, false)), Optional.empty()));
        List<Notificacao> geradas = motor.gerar(
                fato(TipoAlerta.PENDURADO),
                RegraAlerta.padrao(CLUBE, TipoAlerta.PENDURADO),
                List.of(gestor, comissao),
                prefs,
                Set.of(),
                true,
                Set.of(),
                AGORA);
        assertThat(geradas).singleElement().satisfies(n -> {
            assertThat(n.usuarioId()).isEqualTo(comissao.usuarioId());
            assertThat(n.emailEnviarEm()).isNull();
        });
    }

    @Test
    void whatsappExigeConsentimentoEEscolha() {
        Destinatario gestor = UM_POR_PERFIL.get(Perfil.GESTOR);
        Map<UUID, PreferenciasDoUsuario> soWhatsapp = Map.of(
                gestor.usuarioId(),
                new PreferenciasDoUsuario(
                        gestor.usuarioId(),
                        Map.of(TipoAlerta.PENDURADO, new Canais(false, false, true)),
                        Optional.empty()));
        RegraAlerta regra = RegraAlerta.padrao(CLUBE, TipoAlerta.PENDURADO);
        Fato fato = fato(TipoAlerta.PENDURADO);

        assertThat(motor.gerar(fato, regra, List.of(gestor), soWhatsapp, Set.of(), true, Set.of(), AGORA))
                .isEmpty();
        assertThat(motor.gerar(
                        fato, regra, List.of(gestor), soWhatsapp, Set.of(), true, Set.of(gestor.usuarioId()), AGORA))
                .singleElement()
                .satisfies(n -> {
                    assertThat(n.painel()).isFalse();
                    assertThat(n.emailEnviarEm()).isNull();
                });
        // Consentimento sem escolha do tipo não liga nada.
        assertThat(Canais.PADRAO.whatsapp()).isFalse();
    }

    @Test
    void horarioSilenciosoAdiaSoOsNaoCriticos() {
        Destinatario comissao = UM_POR_PERFIL.get(Perfil.COMISSAO_TECNICA);
        Map<UUID, PreferenciasDoUsuario> prefs = Map.of(
                comissao.usuarioId(),
                new PreferenciasDoUsuario(
                        comissao.usuarioId(),
                        Map.of(),
                        Optional.of(new HorarioSilencioso(LocalTime.of(22, 0), LocalTime.of(7, 0)))));
        Notificacao pendurado = motor.gerar(
                        fato(TipoAlerta.PENDURADO),
                        RegraAlerta.padrao(CLUBE, TipoAlerta.PENDURADO),
                        List.of(comissao),
                        prefs,
                        Set.of(),
                        true,
                        Set.of(),
                        AGORA)
                .getFirst();
        // 23h: o e-mail espera até as 7h do dia seguinte (10h UTC). O painel mostra na hora.
        assertThat(pendurado.emailEnviarEm()).isEqualTo(Instant.parse("2026-12-08T10:00:00Z"));
        assertThat(pendurado.painel()).isTrue();

        Notificacao lesao = motor.gerar(
                        fato(TipoAlerta.LESAO),
                        RegraAlerta.padrao(CLUBE, TipoAlerta.LESAO),
                        List.of(comissao),
                        prefs,
                        Set.of(),
                        true,
                        Set.of(),
                        AGORA)
                .getFirst();
        assertThat(lesao.emailEnviarEm()).isEqualTo(AGORA);
    }

    @Test
    void semCanalDeEmailFicaSoNoPainelERegraDesligadaNaoGeraNada() {
        Destinatario gestor = UM_POR_PERFIL.get(Perfil.GESTOR);
        assertThat(motor.gerar(
                                fato(TipoAlerta.SUSPENSAO),
                                RegraAlerta.padrao(CLUBE, TipoAlerta.SUSPENSAO),
                                List.of(gestor),
                                Map.of(),
                                Set.of(),
                                false,
                                Set.of(),
                                AGORA)
                        .getFirst()
                        .emailEnviarEm())
                .isNull();
        RegraAlerta desligada =
                new RegraAlerta(CLUBE, TipoAlerta.SUSPENSAO, Prioridade.CRITICO, Set.of(Perfil.GESTOR), false);
        assertThat(motor.gerar(
                        fato(TipoAlerta.SUSPENSAO),
                        desligada,
                        List.of(gestor),
                        Map.of(),
                        Set.of(),
                        true,
                        Set.of(),
                        AGORA))
                .isEmpty();
    }

    @Test
    void textoDeLesaoERetornoTrazSoStatusEPrevisao() {
        Fato lesao = new Fato.LesaoRegistrada(CLUBE, ATLETA, "Caio", LocalDate.of(2026, 12, 20), UUID.randomUUID());
        assertThat(lesao.titulo()).isEqualTo("Caio está indisponível");
        assertThat(lesao.mensagem()).isEqualTo("Previsão de retorno: 20/12/2026.");
        Fato retorno = new Fato.RetornoDeLesao(CLUBE, ATLETA, "Caio", false, null, UUID.randomUUID());
        assertThat(retorno.titulo() + retorno.mensagem()).isEqualTo("Caio está em retornoSem previsão de retorno.");
        // Os fatos de saúde não têm campo para diagnóstico ou tratamento.
        assertThat(Arrays.stream(Fato.LesaoRegistrada.class.getRecordComponents())
                        .map(c -> c.getName()))
                .containsExactly("clubeId", "atletaId", "atleta", "previsaoRetorno", "fatoId");
    }

    @Test
    void horarioSilenciosoQueCruzaAMeiaNoite() {
        HorarioSilencioso s = new HorarioSilencioso(LocalTime.of(22, 0), LocalTime.of(7, 0));
        assertThat(s.contem(LocalTime.of(23, 30))).isTrue();
        assertThat(s.contem(LocalTime.of(6, 59))).isTrue();
        assertThat(s.contem(LocalTime.of(7, 0))).isFalse();
        assertThat(s.contem(LocalTime.of(12, 0))).isFalse();
        HorarioSilencioso tarde = new HorarioSilencioso(LocalTime.of(13, 0), LocalTime.of(15, 0));
        assertThat(tarde.contem(LocalTime.of(14, 0))).isTrue();
        assertThat(tarde.contem(LocalTime.of(15, 0))).isFalse();
    }
}
