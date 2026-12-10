package br.com.gestaofutebol.calendario;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.CampeonatoCurto;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** T011: tabela calculada do campeonato curto completo (fixture), filtros, regras e isolamento. */
@TesteDeIntegracao
class ClassificacaoIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    Clube clube;
    Usuario gestor;
    Usuario analista;
    Competicao liga;
    CampeonatoCurto campeonato;
    /** Nome do time na fixture -> id do time criado (o "Alvorada" é o time do clube). */
    final Map<String, UUID> times = new HashMap<>();

    final Map<UUID, String> nomes = new HashMap<>();

    @BeforeEach
    void preparar() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        liga = cenario.novaCompeticao(clube.id());
        campeonato = CampeonatoCurto.ler();
        for (String nome : campeonato.times()) {
            UUID id = nome.equals("Alvorada")
                    ? clube.timeId()
                    : cenario.novoTime().id();
            times.put(nome, id);
            nomes.put(id, nome);
        }
        for (CampeonatoCurto.JogoDoArquivo j : campeonato.jogos()) {
            Partida p = cenario.novaPartida(
                    liga, j.rodada(), j.dataHora(), times.get(j.mandante()), times.get(j.visitante()));
            cenario.resultado(p, SituacaoPartida.ENCERRADA, new Placar(j.golsMandante(), j.golsVisitante()));
        }
    }

    private ResultActions tabela(String consulta) throws Exception {
        return mvc.perform(get("/api/v1/competicoes/" + liga.id() + "/classificacao" + consulta)
                .header("Authorization", bearer(mvc, analista)));
    }

    private List<String> ordem(ResultActions r) throws Exception {
        List<String> ids = JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.linhas[*].time.id");
        return ids.stream().map(id -> nomes.get(UUID.fromString(id))).toList();
    }

    @Test
    void tabelaDoCampeonatoCurtoBateComOEsperado() throws Exception {
        ResultActions r = tabela("")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linhas", hasSize(4)))
                .andExpect(jsonPath("$.linhas[*].pontos", contains(9, 9, 8, 5)))
                .andExpect(jsonPath("$.linhas[0].posicao").value(1))
                .andExpect(jsonPath("$.linhas[0].saldo").value(4))
                .andExpect(
                        jsonPath("$.linhas[0].ultimos", contains("VITORIA", "EMPATE", "EMPATE", "EMPATE", "DERROTA")))
                .andExpect(jsonPath("$.timeDoClubeId").value(clube.timeId().toString()))
                .andExpect(jsonPath("$.rodadas", contains(1, 2, 3, 4, 5, 6)))
                .andExpect(jsonPath(
                        "$.criterios[*].criterio",
                        contains("VITORIAS", "SALDO_DE_GOLS", "GOLS_PRO", "CONFRONTO_DIRETO")))
                .andExpect(jsonPath("$.proximoAdversarioId").isEmpty());
        assertThat(ordem(r)).containsExactlyElementsOf(campeonato.ordem("geral"));
    }

    @Test
    void filtrosRecalculamATabela() throws Exception {
        assertThat(ordem(tabela("?mando=MANDANTE"))).containsExactlyElementsOf(campeonato.ordem("mandante"));
        assertThat(ordem(tabela("?mando=VISITANTE"))).containsExactlyElementsOf(campeonato.ordem("visitante"));
        assertThat(ordem(
                        tabela("?ateRodada=2").andExpect(jsonPath("$.ateRodada").value(2))))
                .containsExactlyElementsOf(campeonato.ordem("ateRodada2"));
    }

    @Test
    void criterioEZonasEditaveisMudamATabelaSemCodigo() throws Exception {
        mvc.perform(put("/api/v1/competicoes/" + liga.id() + "/regras-classificacao")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"criterios":["CONFRONTO_DIRETO","VITORIAS","SALDO_DE_GOLS"],
                                 "zonas":[{"inicio":4,"fim":4,"nome":"Rebaixamento","cor":"PERIGO"},
                                          {"inicio":1,"fim":1,"nome":"Campeão","cor":"PRINCIPAL"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zonas[*].nome", contains("Campeão", "Rebaixamento")));
        ResultActions r = tabela("")
                .andExpect(jsonPath("$.zonas", hasSize(2)))
                .andExpect(jsonPath("$.zonas[1].cor").value("PERIGO"));
        assertThat(ordem(r)).containsExactlyElementsOf(campeonato.ordem("confrontoDiretoPrimeiro"));

        // Outra temporada (outra competição) não herda as regras.
        Competicao proxima = cenario.novaCompeticao(clube.id());
        mvc.perform(get("/api/v1/competicoes/" + proxima.id() + "/classificacao")
                        .header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.zonas", hasSize(0)))
                .andExpect(jsonPath("$.linhas", hasSize(0)));

        mvc.perform(put("/api/v1/competicoes/" + liga.id() + "/regras-classificacao")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"criterios\":[],\"zonas\":[{\"inicio\":1,\"fim\":3,\"nome\":\"A\",\"cor\":\"PRINCIPAL\"},"
                                        + "{\"inicio\":3,\"fim\":4,\"nome\":\"B\",\"cor\":\"PERIGO\"}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void jogosPendentesNaoContamEOProximoAdversarioAparece() throws Exception {
        UUID novo = cenario.novoTime().id();
        nomes.put(novo, "Novato");
        Instant depois = campeonato.jogos().getLast().dataHora().plus(7, ChronoUnit.DAYS);
        cenario.novaPartida(liga, 7, depois, clube.timeId(), novo);
        Partida emAndamento = cenario.novaPartida(
                liga, 7, depois.plus(1, ChronoUnit.HOURS), times.get("Dragões"), times.get("Bandeirantes"));
        cenario.resultado(emAndamento, SituacaoPartida.EM_ANDAMENTO, new Placar(5, 0));

        ResultActions r = tabela("")
                .andExpect(jsonPath("$.linhas", hasSize(5)))
                .andExpect(jsonPath("$.linhas[4].jogos").value(0))
                .andExpect(jsonPath("$.linhas[*].pontos", contains(9, 9, 8, 5, 0)))
                .andExpect(jsonPath("$.proximoAdversarioId").value(novo.toString()));
        assertThat(ordem(r).getLast()).isEqualTo("Novato");

        mvc.perform(get("/api/v1/competicoes/" + liga.id() + "/times/" + novo)
                        .header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.partidas", hasSize(1)))
                .andExpect(jsonPath("$.partidas[0].situacao").value("AGENDADA"));
    }

    @Test
    void mataMataMostraAsChaves() throws Exception {
        Competicao copa = cenario.novaCompeticao(clube.id(), TipoCompeticao.MATA_MATA);
        UUID adversario = times.get("Bandeirantes");
        Instant base = Instant.parse("2026-08-01T19:00:00Z");
        cenario.resultado(
                cenario.novaPartida(copa, 1, base, clube.timeId(), adversario),
                SituacaoPartida.ENCERRADA,
                new Placar(2, 0));
        cenario.resultado(
                cenario.novaPartida(copa, 1, base.plus(7, ChronoUnit.DAYS), adversario, clube.timeId()),
                SituacaoPartida.ENCERRADA,
                new Placar(1, 0));
        String token = bearer(mvc, analista);
        mvc.perform(get("/api/v1/competicoes/" + copa.id() + "/chaves").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fases", hasSize(1)))
                .andExpect(jsonPath("$.fases[0].confrontos[0].golsA").value(2))
                .andExpect(jsonPath("$.fases[0].confrontos[0].golsB").value(1))
                .andExpect(jsonPath("$.fases[0].confrontos[0].vencedorId")
                        .value(clube.timeId().toString()))
                .andExpect(jsonPath("$.fases[0].confrontos[0].jogos", hasSize(2)));
        mvc.perform(get("/api/v1/competicoes/" + copa.id() + "/classificacao").header("Authorization", token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void outroClubeNaoVeATabela() throws Exception {
        Clube outro = cenario.novoClube();
        Usuario deFora = cenario.novoUsuario(outro.id(), Perfil.GESTOR);
        mvc.perform(get("/api/v1/competicoes/" + liga.id() + "/classificacao")
                        .header("Authorization", bearer(mvc, deFora)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/competicoes/" + liga.id() + "/regras-classificacao")
                        .header("Authorization", bearer(mvc, deFora))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"criterios\":[],\"zonas\":[]}"))
                .andExpect(status().isNotFound());
    }
}
