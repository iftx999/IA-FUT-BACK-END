package br.com.gestaofutebol.carga;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@TesteDeIntegracao
class CargaIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    private Clube clube;
    private Usuario gestor;
    private Usuario preparador;
    private Usuario comissao;
    private List<Atleta> atletas;
    private Competicao competicao;
    private LocalDate hoje;

    @BeforeEach
    void elenco() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        preparador = cenario.novoUsuario(clube.id(), Perfil.PREPARACAO_FISICA);
        comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        atletas = IntStream.range(0, 16)
                .mapToObj(i -> cenario.novoAtleta(clube.id(), "Atleta " + (char) ('A' + i), Posicao.MEIO_CAMPO))
                .toList();
        competicao = cenario.novaCompeticao(clube.id());
        hoje = LocalDate.now(Calendario.FUSO);
    }

    @Test
    void minutosBatemComEscalacaoSubstituicoesEExpulsao() throws Exception {
        Partida jogo = jogoEncerrado(3);
        escalar(jogo);
        // Vermelho no titular 2 aos 80'.
        mvc.perform(post("/api/v1/partidas/" + jogo.id() + "/cartoes")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"atletaId\":\"%s\",\"tipo\":\"VERMELHO\",\"minuto\":80}".formatted(atleta(2))))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/partidas/" + jogo.id() + "/minutos").header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duracaoMin").value(90))
                .andExpect(jsonPath("$.duracaoRegistrada").value(false))
                .andExpect(jsonPath("$.participacoes", hasSize(11)));

        mvc.perform(put("/api/v1/partidas/" + jogo.id() + "/minutos")
                        .header("Authorization", bearer(mvc, preparador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"duracaoMin":95,"substituicoes":[
                                  {"minuto":60,"saiId":"%s","entraId":"%s"},
                                  {"minuto":75,"saiId":"%s","entraId":"%s"}]}""".formatted(atleta(9), atleta(11), atleta(11), atleta(12))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duracaoMin").value(95))
                .andExpect(jsonPath("$.participacoes", hasSize(13)))
                .andExpect(jsonPath(minutosDe(0)).value(95))
                .andExpect(jsonPath(minutosDe(2)).value(80))
                .andExpect(jsonPath(minutosDe(9)).value(60))
                .andExpect(jsonPath(minutosDe(11)).value(15))
                .andExpect(jsonPath(minutosDe(12)).value(20))
                .andExpect(jsonPath("$.participacoes[?(@.atletaId=='%s')].expulso".formatted(atleta(2)))
                        .value(true));

        // Uma versão B guardada (T034) não conta: só a versão do jogo entra nos minutos.
        String outros =
                IntStream.range(5, 16).mapToObj(i -> "\"" + atleta(i) + "\"").collect(Collectors.joining(","));
        mvc.perform(put("/api/v1/partidas/" + jogo.id() + "/escalacao?versao=B")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"formacao\":\"4-4-2\",\"titulares\":[%s],\"reservas\":[]}".formatted(outros)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/partidas/" + jogo.id() + "/minutos").header("Authorization", bearer(mvc, comissao)))
                .andExpect(jsonPath("$.participacoes", hasSize(13)))
                .andExpect(jsonPath(minutosDe(0)).value(95));

        // Reserva que já entrou não entra de novo.
        mvc.perform(put("/api/v1/partidas/" + jogo.id() + "/minutos")
                        .header("Authorization", bearer(mvc, comissao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"duracaoMin":90,"substituicoes":[
                                  {"minuto":60,"saiId":"%s","entraId":"%s"},
                                  {"minuto":70,"saiId":"%s","entraId":"%s"}]}""".formatted(atleta(9), atleta(11), atleta(8), atleta(11))))
                .andExpect(status().isBadRequest());

        mvc.perform(get(resumo(7)).header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath(noResumo(0, "minutosJogados")).value(95))
                .andExpect(jsonPath(noResumo(0, "jogos")).value(1))
                .andExpect(jsonPath(noResumo(0, "jogosEmSequencia")).value(1))
                .andExpect(jsonPath(noResumo(0, "diasDesdeUltimoJogo")).value(3))
                .andExpect(jsonPath(noResumo(11, "minutosJogados")).value(15))
                .andExpect(jsonPath(noResumo(15, "jogos")).value(0))
                .andExpect(jsonPath(noResumo(15, "jogosEmSequencia")).value(0));
    }

    @Test
    void doisJogosDaoSequenciaEIntervalo() throws Exception {
        escalar(jogoEncerrado(6));
        escalar(jogoEncerrado(2));
        mvc.perform(get(resumo(14)).header("Authorization", bearer(mvc, preparador)))
                .andExpect(jsonPath(noResumo(0, "jogos")).value(2))
                .andExpect(jsonPath(noResumo(0, "jogosEmSequencia")).value(2))
                .andExpect(jsonPath(noResumo(0, "menorIntervaloDias")).value(4))
                .andExpect(jsonPath(noResumo(0, "minutosJogados")).value(180));
    }

    @Test
    void minutosPrecisamDeEscalacaoEPartidaIniciada() throws Exception {
        Partida encerrada = jogoEncerrado(1);
        String corpo = "{\"duracaoMin\":90,\"substituicoes\":[]}";
        mvc.perform(put("/api/v1/partidas/" + encerrada.id() + "/minutos")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isConflict());

        Partida futura = cenario.novaPartida(
                competicao,
                9,
                Instant.now().plus(Duration.ofDays(3)).truncatedTo(ChronoUnit.MINUTES),
                clube.timeId(),
                cenario.novoTime().id());
        escalar(futura);
        mvc.perform(put("/api/v1/partidas/" + futura.id() + "/minutos")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/partidas/" + futura.id() + "/minutos").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.podeRegistrar").value(false));
    }

    @Test
    void cargaLancadaEmGrupoAparecenaTelaDoAtleta() throws Exception {
        mvc.perform(post("/api/v1/cargas")
                        .header("Authorization", bearer(mvc, preparador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"data":"%s","sessao":1,"atletas":[
                                  {"atletaId":"%s","minutos":75,"carga":450,"pse":6},
                                  {"atletaId":"%s","minutos":60,"carga":300.5}]}""".formatted(hoje, atleta(0), atleta(1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].origem").value("MANUAL"));

        mvc.perform(get(detalhe(0)).header("Authorization", bearer(mvc, preparador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessoes", hasSize(1)))
                .andExpect(jsonPath("$.sessoes[0].carga").value(450))
                .andExpect(jsonPath("$.sessoes[0].pse").value(6))
                .andExpect(jsonPath("$.resumo.cargaTotal").value(450))
                .andExpect(jsonPath("$.resumo.minutosDeTreino").value(75));

        // Mesmo atleta, data e sessão: substitui.
        String resposta = mvc.perform(post("/api/v1/cargas")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"%s\",\"atletas\":[{\"atletaId\":\"%s\",\"minutos\":80,\"carga\":500}]}"
                                .formatted(hoje, atleta(0))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        mvc.perform(get(detalhe(0)).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.sessoes", hasSize(1)))
                .andExpect(jsonPath("$.sessoes[0].carga").value(500));

        String id = JsonPath.read(resposta, "$[0].id");
        mvc.perform(delete("/api/v1/cargas/" + id).header("Authorization", bearer(mvc, preparador)))
                .andExpect(status().isNoContent());
        mvc.perform(get(detalhe(0)).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.sessoes", hasSize(0)));
    }

    @Test
    void lancamentoRecusaDataFuturaEAtletaDeFora() throws Exception {
        mvc.perform(post("/api/v1/cargas")
                        .header("Authorization", bearer(mvc, preparador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"%s\",\"atletas\":[{\"atletaId\":\"%s\",\"minutos\":60,\"carga\":300}]}"
                                .formatted(hoje.plusDays(1), atleta(0))))
                .andExpect(status().isBadRequest());
        Atleta deOutroClube = cenario.novoAtleta(cenario.novoClube().id(), "Intruso", Posicao.GOLEIRO);
        mvc.perform(post("/api/v1/cargas")
                        .header("Authorization", bearer(mvc, preparador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"%s\",\"atletas\":[{\"atletaId\":\"%s\",\"minutos\":60,\"carga\":300}]}"
                                .formatted(hoje, deOutroClube.id())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void csvImportaAsValidasEListaOsErrosPorLinha() throws Exception {
        String data = hoje.minusDays(1).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"));
        String csv = """
                Atleta;Data;Sessão;Minutos;Carga;PSE
                atleta a;%1$s;1;70;420,5;6
                Fulano Inexistente;%1$s;1;70;420;6
                Atleta B;%1$s;2;0;420;6
                Atleta C;%1$s;1;55;330;5
                """.formatted(data);
        // Excel em português grava em Windows-1252.
        var arquivo = new MockMultipartFile(
                "arquivo", "carga.csv", "text/csv", csv.getBytes(Charset.forName("windows-1252")));

        mvc.perform(multipart("/api/v1/cargas/importacao")
                        .file(arquivo)
                        .header("Authorization", bearer(mvc, preparador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importadas").value(2))
                .andExpect(jsonPath("$.erros", hasSize(2)))
                .andExpect(jsonPath("$.erros[0].linha").value(3))
                .andExpect(jsonPath("$.erros[0].mensagem", containsString("não encontrado")))
                .andExpect(jsonPath("$.erros[1].linha").value(4))
                .andExpect(jsonPath("$.erros[1].mensagem", containsString("minutos")));

        mvc.perform(get(detalhe(0)).header("Authorization", bearer(mvc, preparador)))
                .andExpect(jsonPath("$.sessoes", hasSize(1)))
                .andExpect(jsonPath("$.sessoes[0].carga").value(420.5))
                .andExpect(jsonPath("$.sessoes[0].origem").value("CSV"));

        // Reimportar o mesmo arquivo não duplica.
        mvc.perform(multipart("/api/v1/cargas/importacao")
                        .file(new MockMultipartFile(
                                "arquivo", "carga.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", bearer(mvc, preparador)))
                .andExpect(jsonPath("$.importadas").value(2));
        mvc.perform(get(resumo(7)).header("Authorization", bearer(mvc, preparador)))
                .andExpect(jsonPath(noResumo(0, "sessoes")).value(1))
                .andExpect(jsonPath(noResumo(2, "cargaTotal")).value(330.0));
    }

    @Test
    void permissoesEIsolamento() throws Exception {
        Usuario medico = cenario.novoUsuario(clube.id(), Perfil.MEDICO);
        mvc.perform(get(resumo(7)).header("Authorization", bearer(mvc, medico))).andExpect(status().isForbidden());
        // Comissão vê o resumo, não o detalhe nem lança.
        mvc.perform(get(detalhe(0)).header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/cargas")
                        .header("Authorization", bearer(mvc, comissao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"%s\",\"atletas\":[{\"atletaId\":\"%s\",\"minutos\":60,\"carga\":300}]}"
                                .formatted(hoje, atleta(0))))
                .andExpect(status().isForbidden());

        Usuario preparadorDeOutroClube = cenario.novoUsuario(Perfil.PREPARACAO_FISICA);
        mvc.perform(get(detalhe(0)).header("Authorization", bearer(mvc, preparadorDeOutroClube)))
                .andExpect(status().isNotFound());
        mvc.perform(get(resumo(7)).header("Authorization", bearer(mvc, preparadorDeOutroClube)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        Partida jogo = jogoEncerrado(1);
        mvc.perform(get("/api/v1/partidas/" + jogo.id() + "/minutos")
                        .header("Authorization", bearer(mvc, preparadorDeOutroClube)))
                .andExpect(status().isNotFound());
    }

    @Test
    void periodoInvalido() throws Exception {
        mvc.perform(get("/api/v1/carga/resumo?de=%s&ate=%s".formatted(hoje, hoje.minusDays(1)))
                        .header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/carga/resumo?de=%s&ate=%s".formatted(hoje.minusYears(2), hoje))
                        .header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isBadRequest());
    }

    private UUID atleta(int i) {
        return atletas.get(i).id();
    }

    private String minutosDe(int i) {
        return "$.participacoes[?(@.atletaId=='%s')].minutos".formatted(atleta(i));
    }

    private String noResumo(int i, String campo) {
        return "$.itens[?(@.atletaId=='%s')].%s".formatted(atleta(i), campo);
    }

    private String resumo(int dias) {
        return "/api/v1/carga/resumo?de=%s&ate=%s".formatted(hoje.minusDays(dias), hoje);
    }

    private String detalhe(int i) {
        return "/api/v1/atletas/%s/carga?de=%s&ate=%s".formatted(atleta(i), hoje.minusDays(28), hoje);
    }

    private Partida jogoEncerrado(int diasAtras) {
        Partida p = cenario.novaPartida(
                competicao,
                diasAtras + 1,
                Instant.now().minus(Duration.ofDays(diasAtras)).truncatedTo(ChronoUnit.MINUTES),
                clube.timeId(),
                cenario.novoTime().id());
        return cenario.resultado(p, SituacaoPartida.ENCERRADA, new Placar(1, 0));
    }

    /** Titulares: atletas 0 a 10; reservas: 11 a 14. O atleta 15 fica fora. */
    private void escalar(Partida jogo) throws Exception {
        String titulares =
                IntStream.range(0, 11).mapToObj(i -> "\"" + atleta(i) + "\"").collect(Collectors.joining(","));
        String reservas =
                IntStream.range(11, 15).mapToObj(i -> "\"" + atleta(i) + "\"").collect(Collectors.joining(","));
        mvc.perform(put("/api/v1/partidas/" + jogo.id() + "/escalacao")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"formacao\":\"4-3-3\",\"titulares\":[%s],\"reservas\":[%s]}"
                                .formatted(titulares, reservas)))
                .andExpect(status().isOk());
    }
}
