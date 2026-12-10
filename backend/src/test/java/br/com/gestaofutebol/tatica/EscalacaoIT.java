package br.com.gestaofutebol.tatica;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** T009: escalação por partida, comparação com a anterior, regras e permissões. */
@TesteDeIntegracao
class EscalacaoIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    Clube clube;
    String gestor;
    String comissao;
    String preparacao;
    List<Atleta> elenco;
    Competicao competicao;
    Partida primeira;
    Partida segunda;

    @BeforeEach
    void preparar() throws Exception {
        clube = cenario.novoClube();
        gestor = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.GESTOR));
        comissao = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA));
        preparacao = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.PREPARACAO_FISICA));
        elenco = IntStream.range(0, 14)
                .mapToObj(i -> cenario.novoAtleta(clube.id(), "Atleta " + i, Posicao.MEIO_CAMPO))
                .toList();
        competicao = cenario.novaCompeticao(clube.id());
        UUID adversario = cenario.novoTime().id();
        primeira =
                cenario.novaPartida(competicao, 1, Instant.parse("2027-04-18T19:00:00Z"), clube.timeId(), adversario);
        segunda = cenario.novaPartida(competicao, 2, Instant.parse("2027-04-25T19:00:00Z"), adversario, clube.timeId());
    }

    private static String ids(List<Atleta> atletas) {
        return atletas.stream().map(a -> "\"" + a.id() + "\"").collect(Collectors.joining(","));
    }

    private ResultActions salvar(
            String token, Partida partida, String formacao, List<Atleta> titulares, List<Atleta> reservas)
            throws Exception {
        return mvc.perform(put("/api/v1/partidas/" + partida.id() + "/escalacao")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"formacao\":\"%s\",\"titulares\":[%s],\"reservas\":[%s]}"
                        .formatted(formacao, ids(titulares), ids(reservas))));
    }

    private ResultActions obter(String token, Partida partida) throws Exception {
        return mvc.perform(
                get("/api/v1/partidas/" + partida.id() + "/escalacao").header("Authorization", token));
    }

    @Test
    void formacoesVemDaConfiguracao() throws Exception {
        mvc.perform(get("/api/v1/formacoes").header("Authorization", preparacao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[?(@.codigo=='4-3-3')].vagas[0].rotulo")
                        .value("GOL"))
                .andExpect(jsonPath("$.itens[?(@.codigo=='4-4-2')]").exists())
                .andExpect(jsonPath("$.itens[?(@.codigo=='3-5-2')]").exists())
                .andExpect(jsonPath("$.itens[0].vagas", hasSize(11)));
    }

    @Test
    void salvaReabreESubstituiAEscalacao() throws Exception {
        obter(gestor, primeira)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atual").isEmpty())
                .andExpect(jsonPath("$.anterior").isEmpty())
                .andExpect(jsonPath("$.maximoReservas").value(12));

        salvar(comissao, primeira, "4-3-3", elenco.subList(0, 11), elenco.subList(11, 13))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.titulares[0].id").value(elenco.get(0).id().toString()))
                .andExpect(jsonPath("$.reservas", hasSize(2)));

        // Troca formação, inverte duas vagas e muda o banco.
        List<Atleta> novos = new java.util.ArrayList<>(elenco.subList(0, 11));
        java.util.Collections.swap(novos, 0, 10);
        salvar(gestor, primeira, "3-5-2", novos, elenco.subList(13, 14)).andExpect(status().isOk());

        obter(preparacao, primeira)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atual.formacao").value("3-5-2"))
                .andExpect(jsonPath("$.atual.titulares", hasSize(11)))
                .andExpect(jsonPath("$.atual.titulares[0].id")
                        .value(elenco.get(10).id().toString()))
                .andExpect(jsonPath("$.atual.titulares[10].id")
                        .value(elenco.get(0).id().toString()))
                .andExpect(jsonPath("$.atual.reservas[0].id")
                        .value(elenco.get(13).id().toString()))
                .andExpect(jsonPath("$.atual.reservas", hasSize(1)));
    }

    @Test
    void mostraAEscalacaoDaPartidaAnteriorParaComparar() throws Exception {
        salvar(gestor, primeira, "4-4-2", elenco.subList(0, 11), List.of()).andExpect(status().isOk());
        obter(gestor, segunda)
                .andExpect(jsonPath("$.atual").isEmpty())
                .andExpect(jsonPath("$.anterior.partidaId").value(primeira.id().toString()))
                .andExpect(jsonPath("$.anterior.formacao").value("4-4-2"));
        obter(gestor, primeira).andExpect(jsonPath("$.anterior").isEmpty());
    }

    @Test
    void aplicaAsRegrasDaEscalacao() throws Exception {
        salvar(gestor, primeira, "4-3-3", elenco.subList(0, 10), List.of()).andExpect(status().isBadRequest());
        salvar(gestor, primeira, "4-3-3", elenco.subList(0, 11), elenco.subList(10, 11))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("atleta repetido na escalação"));
        salvar(gestor, primeira, "2-2-6", elenco.subList(0, 11), List.of())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("formação desconhecida: 2-2-6"));

        Clube outro = cenario.novoClube();
        Atleta deFora = cenario.novoAtleta(outro.id(), "De Fora", Posicao.GOLEIRO);
        List<Atleta> comDeFora = new java.util.ArrayList<>(elenco.subList(0, 10));
        comDeFora.add(deFora);
        salvar(gestor, primeira, "4-3-3", comDeFora, List.of())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("só atletas ativos do elenco podem ser escalados"));

        mvc.perform(post("/api/v1/atletas/" + elenco.get(13).id() + "/inativar").header("Authorization", gestor))
                .andExpect(status().isOk());
        salvar(gestor, primeira, "4-3-3", elenco.subList(0, 11), elenco.subList(13, 14))
                .andExpect(status().isBadRequest());

        UUID a = cenario.novoTime().id();
        Partida alheia = cenario.novaPartida(
                competicao,
                3,
                Instant.parse("2027-05-02T19:00:00Z"),
                a,
                cenario.novoTime().id());
        salvar(gestor, alheia, "4-3-3", elenco.subList(0, 11), List.of())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("a partida não é do time do clube"));
    }

    private ResultActions salvarVersao(String token, Partida partida, String versao, String desenho) throws Exception {
        return mvc.perform(put("/api/v1/partidas/" + partida.id() + "/escalacao?versao=" + versao)
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"formacao\":\"4-3-3\",\"titulares\":[%s],\"reservas\":[],%s}"
                        .formatted(ids(elenco.subList(0, 11)), desenho)));
    }

    private ResultActions usarNoJogo(String token, Partida partida, String versao) throws Exception {
        return mvc.perform(put("/api/v1/partidas/" + partida.id() + "/escalacao/versao-do-jogo?versao=" + versao)
                .header("Authorization", token));
    }

    private static String seta(UUID atleta, String funcao, double x, double y) {
        return "{\"atletaId\":\"%s\",\"funcao\":\"%s\",\"x\":%s,\"y\":%s}".formatted(atleta, funcao, x, y);
    }

    @Test
    void posicoesLivresESetasReabremComoForamSalvas() throws Exception {
        UUID lateral = elenco.get(1).id();
        UUID volante = elenco.get(5).id();
        salvarVersao(
                        comissao,
                        primeira,
                        "A",
                        "\"posicoes\":[{\"vaga\":5,\"x\":41.237,\"y\":38}],\"setas\":[%s,%s]"
                                .formatted(seta(lateral, "APOIO", 88, 81.5), seta(volante, "MARCACAO", 30, 55)))
                .andExpect(status().isOk());
        obter(preparacao, primeira)
                .andExpect(jsonPath("$.maximoSetas").value(30))
                .andExpect(jsonPath("$.atual.titulares", hasSize(11)))
                .andExpect(jsonPath("$.atual.posicoes", hasSize(1)))
                .andExpect(jsonPath("$.atual.posicoes[0].vaga").value(5))
                .andExpect(jsonPath("$.atual.posicoes[0].x").value(41.24))
                .andExpect(jsonPath("$.atual.posicoes[0].y").value(38.0))
                .andExpect(jsonPath("$.atual.setas", hasSize(2)))
                .andExpect(jsonPath("$.atual.setas[0].atletaId").value(lateral.toString()))
                .andExpect(jsonPath("$.atual.setas[0].funcao").value("APOIO"))
                .andExpect(jsonPath("$.atual.setas[0].y").value(81.5))
                .andExpect(jsonPath("$.atual.setas[1].atletaId").value(volante.toString()));

        // Salvar de novo troca o desenho inteiro.
        salvar(comissao, primeira, "4-3-3", elenco.subList(0, 11), List.of()).andExpect(status().isOk());
        obter(preparacao, primeira)
                .andExpect(jsonPath("$.atual.posicoes", hasSize(0)))
                .andExpect(jsonPath("$.atual.setas", hasSize(0)));
    }

    @Test
    void recusaDesenhoInvalido() throws Exception {
        UUID fora = elenco.get(12).id();
        for (String desenho : List.of(
                "\"posicoes\":[{\"vaga\":5,\"x\":101,\"y\":38}]",
                "\"posicoes\":[{\"vaga\":11,\"x\":10,\"y\":38}]",
                "\"posicoes\":[{\"vaga\":5,\"x\":10}]",
                "\"posicoes\":[{\"vaga\":5,\"x\":10,\"y\":1},{\"vaga\":5,\"x\":10,\"y\":2}]",
                "\"setas\":[" + seta(fora, "APOIO", 50, 50) + "]",
                "\"setas\":[" + seta(elenco.get(1).id(), "DRIBLE", 50, 50) + "]",
                "\"setas\":["
                        + String.join(
                                ",",
                                java.util.Collections.nCopies(
                                        31, seta(elenco.get(1).id(), "APOIO", 50, 50))) + "]")) {
            salvarVersao(gestor, primeira, "A", desenho).andExpect(status().isBadRequest());
        }
        obter(gestor, primeira).andExpect(jsonPath("$.versoes", hasSize(0)));
    }

    @Test
    void guardaAsVersoesAEBESoUmaEDoJogo() throws Exception {
        usarNoJogo(gestor, primeira, "B").andExpect(status().isNotFound());
        salvar(gestor, primeira, "4-4-2", elenco.subList(0, 11), List.of()).andExpect(status().isOk());
        salvarVersao(gestor, primeira, "B", "\"setas\":[" + seta(elenco.get(1).id(), "APOIO", 88, 80) + "]")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versao").value("B"))
                .andExpect(jsonPath("$.principal").value(false));
        obter(preparacao, primeira)
                .andExpect(jsonPath("$.versoes", hasSize(2)))
                .andExpect(jsonPath("$.versoes[0].versao").value("A"))
                .andExpect(jsonPath("$.versoes[0].setas", hasSize(0)))
                .andExpect(jsonPath("$.versoes[1].setas", hasSize(1)))
                .andExpect(jsonPath("$.atual.versao").value("A"));

        usarNoJogo(preparacao, primeira, "B").andExpect(status().isForbidden());
        usarNoJogo(comissao, primeira, "B").andExpect(status().isNoContent());
        // Salvar a outra versão não troca a do jogo.
        salvar(gestor, primeira, "3-5-2", elenco.subList(0, 11), List.of()).andExpect(status().isOk());
        obter(preparacao, primeira)
                .andExpect(jsonPath("$.atual.versao").value("B"))
                .andExpect(jsonPath("$.versoes[0].principal").value(false))
                .andExpect(jsonPath("$.versoes[0].formacao").value("3-5-2"));
        // O jogo seguinte compara com a versão que foi a campo.
        obter(gestor, segunda).andExpect(jsonPath("$.anterior.versao").value("B"));

        usarNoJogo(bearer(mvc, cenario.novoUsuario(cenario.novoClube().id(), Perfil.GESTOR)), primeira, "A")
                .andExpect(status().isNotFound());
    }

    @Test
    void soGestorEComissaoEditam() throws Exception {
        salvar(preparacao, primeira, "4-3-3", elenco.subList(0, 11), List.of()).andExpect(status().isForbidden());
        obter(preparacao, primeira)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atual").isEmpty());
    }

    @Test
    void outroClubeNaoVeAPartida() throws Exception {
        String gestorDeOutro =
                bearer(mvc, cenario.novoUsuario(cenario.novoClube().id(), Perfil.GESTOR));
        obter(gestorDeOutro, primeira).andExpect(status().isNotFound());
        salvar(gestorDeOutro, primeira, "4-3-3", elenco.subList(0, 11), List.of())
                .andExpect(status().isNotFound());
    }

    @Test
    void escalacaoNaoTrazDadoClinico() throws Exception {
        String diagnostico = "Diagnóstico secreto " + UUID.randomUUID();
        cenario.novaLesao(elenco.get(0), diagnostico);
        String corpo = salvar(gestor, primeira, "4-3-3", elenco.subList(0, 11), List.of())
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String lido = obter(gestor, primeira).andReturn().getResponse().getContentAsString();
        assertThat(corpo + lido).doesNotContain(diagnostico).doesNotContain("LESIONADO");
    }
}
