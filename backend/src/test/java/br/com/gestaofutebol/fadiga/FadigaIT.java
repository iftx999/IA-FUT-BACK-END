package br.com.gestaofutebol.fadiga;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@TesteDeIntegracao
class FadigaIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    private Clube clube;
    private Usuario gestor;
    private Usuario preparador;
    private Usuario comissao;
    private Usuario analista;
    private List<Atleta> atletas;
    private Competicao competicao;
    private LocalDate hoje;

    @BeforeEach
    void elenco() {
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        preparador = cenario.novoUsuario(clube.id(), Perfil.PREPARACAO_FISICA);
        comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        analista = cenario.novoUsuario(clube.id(), Perfil.ANALISTA);
        atletas = IntStream.range(0, 16)
                .mapToObj(i -> cenario.novoAtleta(clube.id(), "Atleta " + (char) ('A' + i), Posicao.MEIO_CAMPO))
                .toList();
        competicao = cenario.novaCompeticao(clube.id());
        hoje = LocalDate.now(Calendario.FUSO);
    }

    @Test
    void semConfiguracaoValeASugestaoMarcadaParaRevisao() throws Exception {
        mvc.perform(get("/api/v1/fadiga/regras").header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sugeridas").value(true))
                .andExpect(jsonPath("$.atualizadaPor").doesNotExist())
                .andExpect(jsonPath("$.regras", hasSize(5)))
                .andExpect(jsonPath("$.sugestao", hasSize(5)))
                .andExpect(jsonPath("$.regras[4].tipo").value("CARGA_DE_TREINO"))
                .andExpect(jsonPath("$.regras[4].ativa").value(false));

        mvc.perform(get("/api/v1/fadiga").header("Authorization", bearer(mvc, analista)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regrasSugeridas").value(true))
                .andExpect(jsonPath("$.referencia").value(hoje.toString()))
                .andExpect(jsonPath("$.atletas", hasSize(16)))
                .andExpect(jsonPath(nivel(0)).value("NAO_CALCULADO"))
                .andExpect(jsonPath(motivos(0)).value(contains(containsString("Sem treinos nem jogos"))));
    }

    @Test
    void nivelEMotivoSaemDosJogosEMudamComOLimite() throws Exception {
        escalar(jogoEncerrado(2));
        escalar(jogoEncerrado(5));
        lancarTreino(15, 1, 400);

        // Sugestão: 180 min em 7 dias = média; intervalo de 2 dias < 3 = média.
        mvc.perform(get("/api/v1/fadiga").header("Authorization", bearer(mvc, comissao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath(nivel(0)).value("MEDIA"))
                .andExpect(jsonPath(motivos(0)).value(hasItem("180 min jogados em 7 dias (limite: 180)")))
                .andExpect(
                        jsonPath(motivos(0)).value(hasItem("intervalo de 2 dias desde o último jogo (mínimo: 3 dias)")))
                // Reserva que não entrou e sem treino: sem dado.
                .andExpect(jsonPath(nivel(11)).value("NAO_CALCULADO"))
                // Fora da escalação, só treino: abaixo dos limites.
                .andExpect(jsonPath(nivel(15)).value("BAIXA"))
                .andExpect(jsonPath(motivos(15)).value(contains(containsString("Abaixo dos limites"))));

        String regras = """
                {"regras":[
                  {"tipo":"MINUTOS_JOGADOS","janelaDias":7,"limite":180,"nivel":"ALTA","ativa":true},
                  {"tipo":"CARGA_DE_TREINO","janelaDias":7,"limite":300,"nivel":"MEDIA","ativa":true}]}""";
        mvc.perform(put("/api/v1/fadiga/regras")
                        .header("Authorization", bearer(mvc, preparador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regras))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sugeridas").value(false))
                .andExpect(jsonPath("$.atualizadaPor").value(preparador.nome()))
                .andExpect(jsonPath("$.regras", hasSize(2)));

        mvc.perform(get("/api/v1/fadiga").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.regrasSugeridas").value(false))
                .andExpect(jsonPath(nivel(0)).value("ALTA"))
                .andExpect(jsonPath(motivos(0)).value(contains("180 min jogados em 7 dias (limite: 180)")))
                .andExpect(jsonPath(nivel(15)).value("MEDIA"))
                .andExpect(jsonPath(motivos(15)).value(contains("carga 400 em 7 dias (limite: 300)")));

        // Avaliando daqui a 10 dias, os jogos saem da janela de 7 dias.
        mvc.perform(get("/api/v1/fadiga?data=" + hoje.plusDays(10)).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath(nivel(0)).value("NAO_CALCULADO"));
    }

    @Test
    void partidaSemEscalacaoNaoViraBaixa() throws Exception {
        escalar(jogoEncerrado(4));
        jogoEncerrado(1);
        mvc.perform(get("/api/v1/fadiga").header("Authorization", bearer(mvc, comissao)))
                .andExpect(jsonPath(nivel(0)).value("NAO_CALCULADO"))
                .andExpect(jsonPath(motivos(0)).value(hasItem("1 partida sem escalação salva nos últimos 7 dias")));
    }

    @Test
    void soPreparacaoEGestorEditamERegrasInvalidasSaoRecusadas() throws Exception {
        String valida =
                "{\"regras\":[{\"tipo\":\"JOGOS_NA_JANELA\",\"janelaDias\":7,\"limite\":3,\"nivel\":\"ALTA\",\"ativa\":true}]}";
        mvc.perform(put("/api/v1/fadiga/regras")
                        .header("Authorization", bearer(mvc, comissao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(valida))
                .andExpect(status().isForbidden());
        mvc.perform(
                        put("/api/v1/fadiga/regras")
                                .header("Authorization", bearer(mvc, gestor))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"regras\":[{\"tipo\":\"MINUTOS_JOGADOS\",\"janelaDias\":7,\"nivel\":\"ALTA\",\"ativa\":true}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("limite")));
        mvc.perform(
                        put("/api/v1/fadiga/regras")
                                .header("Authorization", bearer(mvc, gestor))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"regras\":[{\"tipo\":\"INTERVALO_CURTO\",\"limite\":3,\"nivel\":\"BAIXA\",\"ativa\":true}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/fadiga?data=" + hoje.plusYears(2)).header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isBadRequest());

        // Salvar sem regras é permitido: tudo fica "não calculado".
        mvc.perform(put("/api/v1/fadiga/regras")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"regras\":[]}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/fadiga").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath(motivos(0)).value(contains("Nenhuma regra de fadiga ativa no clube")));
    }

    @Test
    void configuracaoIsoladaPorClube() throws Exception {
        mvc.perform(put("/api/v1/fadiga/regras")
                        .header("Authorization", bearer(mvc, preparador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"regras\":[]}"))
                .andExpect(status().isOk());
        Clube outro = cenario.novoClube();
        Usuario gestorDoOutro = cenario.novoUsuario(outro.id(), Perfil.GESTOR);
        mvc.perform(get("/api/v1/fadiga/regras").header("Authorization", bearer(mvc, gestorDoOutro)))
                .andExpect(jsonPath("$.sugeridas").value(true))
                .andExpect(jsonPath("$.regras", hasSize(5)));
        mvc.perform(get("/api/v1/fadiga").header("Authorization", bearer(mvc, gestorDoOutro)))
                .andExpect(jsonPath("$.atletas", hasSize(0)));
    }

    private String nivel(int i) {
        return "$.atletas[?(@.atletaId=='%s')].nivel".formatted(atletas.get(i).id());
    }

    private String motivos(int i) {
        return "$.atletas[?(@.atletaId=='%s')].motivos[*]"
                .formatted(atletas.get(i).id());
    }

    private void lancarTreino(int atleta, int diasAtras, int carga) throws Exception {
        mvc.perform(post("/api/v1/cargas")
                        .header("Authorization", bearer(mvc, preparador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"data\":\"%s\",\"sessao\":1,\"atletas\":[{\"atletaId\":\"%s\",\"minutos\":60,\"carga\":%d}]}"
                                        .formatted(
                                                hoje.minusDays(diasAtras),
                                                atletas.get(atleta).id(),
                                                carga)))
                .andExpect(status().isCreated());
    }

    /** Partida encerrada às 15h (Brasília) de N dias atrás: a data local não depende da hora do teste. */
    private Partida jogoEncerrado(int diasAtras) {
        Instant quando = hoje.minusDays(diasAtras)
                .atTime(LocalTime.of(15, 0))
                .atZone(Calendario.FUSO)
                .toInstant();
        Partida p = cenario.novaPartida(
                competicao,
                diasAtras + 1,
                quando,
                clube.timeId(),
                cenario.novoTime().id());
        return cenario.resultado(p, SituacaoPartida.ENCERRADA, new Placar(1, 0));
    }

    /** Titulares: atletas 0 a 10; reservas: 11 a 14. O atleta 15 fica fora. */
    private void escalar(Partida jogo) throws Exception {
        String titulares = IntStream.range(0, 11)
                .mapToObj(i -> "\"" + atletas.get(i).id() + "\"")
                .collect(Collectors.joining(","));
        String reservas = IntStream.range(11, 15)
                .mapToObj(i -> "\"" + atletas.get(i).id() + "\"")
                .collect(Collectors.joining(","));
        mvc.perform(put("/api/v1/partidas/" + jogo.id() + "/escalacao")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"formacao\":\"4-3-3\",\"titulares\":[%s],\"reservas\":[%s]}"
                                .formatted(titulares, reservas)))
                .andExpect(status().isOk());
    }
}
