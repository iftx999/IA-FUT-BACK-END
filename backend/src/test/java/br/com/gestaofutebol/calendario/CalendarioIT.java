package br.com.gestaofutebol.calendario;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.PartidaEncerrada;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

@TesteDeIntegracao
@RecordApplicationEvents
class CalendarioIT {

    private static final Instant BASE = Instant.parse("2027-04-01T19:00:00Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    ApplicationEvents eventos;

    Clube clube;
    Time nosso;
    Time rival;
    Time terceiro;
    String gestor;
    String comissao;
    String medico;
    Competicao liga;

    @BeforeEach
    void preparar() throws Exception {
        clube = cenario.novoClube();
        nosso = timeDoClube();
        rival = cenario.novoTime();
        terceiro = cenario.novoTime();
        gestor = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.GESTOR));
        comissao = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA));
        medico = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.MEDICO));
        liga = cenario.novaCompeticao(clube.id());
    }

    private Time timeDoClube() {
        return new Time(clube.timeId(), "nosso", "NOS");
    }

    private static String partida(Competicao c, int rodada, String dataHora, Object mandante, Object visitante) {
        return """
                {"competicaoId":"%s","rodada":%d,"dataHora":"%s","mandanteId":"%s","visitanteId":"%s"}""".formatted(c.id(), rodada, dataHora, mandante, visitante);
    }

    private static String resultado(String situacao, Integer mandante, Integer visitante) {
        return "{\"situacao\":\"%s\",\"golsMandante\":%s,\"golsVisitante\":%s}"
                .formatted(situacao, mandante, visitante);
    }

    @Test
    void cargaInicialTrazOsTimesDaSerieAEBEABuscaIgnoraAcento() throws Exception {
        mvc.perform(get("/api/v1/times?nome=sao&tamanho=50").header("Authorization", medico))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[?(@.nome == 'São Paulo')].sigla").value("SAO"))
                .andExpect(jsonPath("$.itens[?(@.nome == 'São Bernardo')]").exists());
        mvc.perform(get("/api/v1/times?nome=GREMIO").header("Authorization", medico))
                .andExpect(jsonPath("$.itens[0].nome").value("Grêmio"));
    }

    @Test
    void cadastraTimeEBarraNomeRepetido() throws Exception {
        mvc.perform(post("/api/v1/times")
                        .header("Authorization", comissao)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Ypiranga-RS\",\"sigla\":\"ypi\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sigla").value("YPI"));
        mvc.perform(post("/api/v1/times")
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"ypiranga-rs\",\"sigla\":\"YPR\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("Já existe")));
    }

    @Test
    void competicaoComMesmoNomeNaTemporadaEhConflito() throws Exception {
        String corpo = "{\"nome\":\"Copa do Brasil\",\"temporada\":2027,\"tipo\":\"MATA_MATA\"}";
        mvc.perform(post("/api/v1/competicoes")
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serie").doesNotExist());
        mvc.perform(post("/api/v1/competicoes")
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo.replace("Copa do Brasil", "copa do brasil")))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/competicoes").header("Authorization", medico))
                .andExpect(jsonPath("$.totalItens").value(2));
    }

    @Test
    void lancaPartidaCriandoARodadaEValidaTimes() throws Exception {
        mvc.perform(post("/api/v1/partidas")
                        .header("Authorization", comissao)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partida(liga, 5, "2027-04-18T16:00:00-03:00", nosso.id(), rival.id())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situacao").value("AGENDADA"))
                .andExpect(jsonPath("$.rodada.numero").value(5))
                .andExpect(jsonPath("$.dataHora").value("2027-04-18T19:00:00Z"))
                .andExpect(jsonPath("$.mandante.id").value(nosso.id().toString()))
                .andExpect(jsonPath("$.visitante.nome").value(rival.nome()))
                .andExpect(jsonPath("$.golsMandante").doesNotExist());

        mvc.perform(post("/api/v1/partidas")
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partida(liga, 6, "2027-04-25T16:00:00-03:00", rival.id(), rival.id())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("diferentes")));
    }

    @Test
    void calendarioSeparaProximosEPassadosEFiltraPorClubeECompeticao() throws Exception {
        Partida passada = cenario.novaPartida(liga, 1, BASE, nosso.id(), rival.id());
        Partida proxima = cenario.novaPartida(liga, 2, BASE.plus(7, ChronoUnit.DAYS), rival.id(), nosso.id());
        cenario.novaPartida(liga, 3, BASE.plus(14, ChronoUnit.DAYS), nosso.id(), terceiro.id());
        cenario.novaPartida(liga, 2, BASE.plus(7, ChronoUnit.DAYS), terceiro.id(), rival.id());
        Competicao copa = cenario.novaCompeticao(clube.id());
        cenario.novaPartida(copa, 1, BASE.plus(3, ChronoUnit.DAYS), nosso.id(), terceiro.id());
        mvc.perform(put("/api/v1/partidas/" + passada.id() + "/resultado")
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resultado("ENCERRADA", 2, 0)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/partidas?competicaoId=" + liga.id()).header("Authorization", medico))
                .andExpect(jsonPath("$.totalItens").value(2))
                .andExpect(jsonPath("$.itens[0].id").value(proxima.id().toString()));
        mvc.perform(get("/api/v1/partidas").header("Authorization", medico))
                .andExpect(jsonPath("$.totalItens").value(3))
                .andExpect(jsonPath("$.itens[0].competicao.id").value(copa.id().toString()));
        mvc.perform(get("/api/v1/partidas?periodo=PASSADAS").header("Authorization", medico))
                .andExpect(jsonPath("$.totalItens").value(1))
                .andExpect(jsonPath("$.itens[0].golsMandante").value(2));
        mvc.perform(get("/api/v1/partidas?apenasDoClube=false&competicaoId=" + liga.id())
                        .header("Authorization", medico))
                .andExpect(jsonPath("$.totalItens").value(3));
    }

    @Test
    void encerrarPublicaOEventoUmaUnicaVez() throws Exception {
        Partida p = cenario.novaPartida(liga, 1, BASE, nosso.id(), rival.id());
        String url = "/api/v1/partidas/" + p.id() + "/resultado";

        for (String corpo : new String[] {
            resultado("EM_ANDAMENTO", 0, 0),
            resultado("ENCERRADA", 1, 0),
            resultado("ENCERRADA", 2, 0),
            resultado("EM_ANDAMENTO", 2, 0),
            resultado("ENCERRADA", 2, 1)
        }) {
            mvc.perform(put(url).header("Authorization", comissao)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpo))
                    .andExpect(status().isOk());
        }

        assertThat(eventos.stream(PartidaEncerrada.class)).singleElement().satisfies(e -> {
            assertThat(e.partidaId()).isEqualTo(p.id());
            assertThat(e.placar().golsMandante()).isEqualTo(1);
        });
        mvc.perform(get("/api/v1/partidas/" + p.id()).header("Authorization", medico))
                .andExpect(jsonPath("$.golsVisitante").value(1));
    }

    @Test
    void resultadoInvalidoEhRecusado() throws Exception {
        Partida p = cenario.novaPartida(liga, 1, BASE, nosso.id(), rival.id());
        String url = "/api/v1/partidas/" + p.id() + "/resultado";
        mvc.perform(put(url).header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resultado("ENCERRADA", null, null)))
                .andExpect(status().isBadRequest());
        mvc.perform(put(url).header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resultado("AGENDADA", 1, 0)))
                .andExpect(status().isBadRequest());
        mvc.perform(put(url).header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resultado("ENCERRADA", 1, null)))
                .andExpect(status().isBadRequest());
        assertThat(eventos.stream(PartidaEncerrada.class)).isEmpty();
    }

    @Test
    void editaDataERodadaMasNaoACompeticao() throws Exception {
        Partida p = cenario.novaPartida(liga, 1, BASE, nosso.id(), rival.id());
        String id = JsonPath.read(
                mvc.perform(put("/api/v1/partidas/" + p.id())
                                .header("Authorization", gestor)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(partida(liga, 9, "2027-05-02T11:00:00-03:00", rival.id(), nosso.id())
                                        .replace("}", ",\"descricaoRodada\":\"Rodada adiada\"}")))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.rodada.numero").value(9))
                        .andExpect(jsonPath("$.rodada.descricao").value("Rodada adiada"))
                        .andExpect(jsonPath("$.mandante.id").value(rival.id().toString()))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
        assertThat(id).isEqualTo(p.id().toString());

        Competicao outra = cenario.novaCompeticao(clube.id());
        mvc.perform(put("/api/v1/partidas/" + p.id())
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partida(outra, 1, "2027-05-02T11:00:00-03:00", rival.id(), nosso.id())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void outroClubeNaoEnxergaNemUsaAsCompeticoesEPartidas() throws Exception {
        Partida p = cenario.novaPartida(liga, 1, BASE, nosso.id(), rival.id());
        Clube outro = cenario.novoClube();
        String gestorDoOutro = bearer(mvc, cenario.novoUsuario(outro.id(), Perfil.GESTOR));

        mvc.perform(get("/api/v1/partidas/" + p.id()).header("Authorization", gestorDoOutro))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/competicoes/" + liga.id()).header("Authorization", gestorDoOutro))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/partidas?apenasDoClube=false").header("Authorization", gestorDoOutro))
                .andExpect(jsonPath("$.totalItens").value(0));
        mvc.perform(post("/api/v1/partidas")
                        .header("Authorization", gestorDoOutro)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partida(liga, 2, "2027-04-18T16:00:00-03:00", rival.id(), terceiro.id())))
                .andExpect(status().isBadRequest());
    }
}
