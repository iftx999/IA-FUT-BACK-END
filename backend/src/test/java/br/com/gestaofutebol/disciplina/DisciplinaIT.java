package br.com.gestaofutebol.disciplina;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.disciplina.dominio.Cartao;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@TesteDeIntegracao
class DisciplinaIT {

    private static final Instant BASE = Instant.parse("2026-03-01T19:00:00Z");
    private static final Placar ZERO = new Placar(0, 0);

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    Clube clube;
    Time rival;
    String gestor;
    String comissao;
    String medico;
    Competicao liga;
    Atleta joao;
    List<Partida> jogos;

    @BeforeEach
    void preparar() throws Exception {
        clube = cenario.novoClube();
        rival = cenario.novoTime();
        gestor = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.GESTOR));
        comissao = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA));
        medico = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.MEDICO));
        liga = cenario.novaCompeticao(clube.id());
        joao = cenario.novoAtleta(clube.id(), "João Pedro", Posicao.VOLANTE);
        jogos = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            jogos.add(cenario.novaPartida(liga, i + 1, BASE.plus(7L * i, ChronoUnit.DAYS), clube.timeId(), rival.id()));
        }
    }

    private Partida encerrar(int indice) {
        Partida p = cenario.resultado(jogos.get(indice), SituacaoPartida.ENCERRADA, ZERO);
        jogos.set(indice, p);
        return p;
    }

    private ResultActions lancar(String token, Partida partida, Atleta atleta, String tipo) throws Exception {
        return mvc.perform(post("/api/v1/partidas/" + partida.id() + "/cartoes")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"atletaId\":\"%s\",\"tipo\":\"%s\",\"minuto\":40}".formatted(atleta.id(), tipo)));
    }

    private ResultActions statusDoJoao() throws Exception {
        return mvc.perform(get("/api/v1/atletas/" + joao.id()).header("Authorization", medico));
    }

    @Test
    void amarelosLevamAPenduradoESuspensoEASuspensaoEhCumpridaNoJogoSeguinte() throws Exception {
        lancar(comissao, encerrar(0), joao, "AMARELO").andExpect(status().isCreated());
        statusDoJoao().andExpect(jsonPath("$.status").value("APTO"));

        lancar(gestor, encerrar(1), joao, "AMARELO").andExpect(status().isCreated());
        statusDoJoao().andExpect(jsonPath("$.status").value("PENDURADO"));

        lancar(comissao, encerrar(2), joao, "AMARELO")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("AMARELO"))
                .andExpect(jsonPath("$.atleta.nome").value("João Pedro"))
                .andExpect(jsonPath("$.partida.rodada.numero").value(3));
        statusDoJoao().andExpect(jsonPath("$.status").value("SUSPENSO"));
        mvc.perform(get("/api/v1/disciplina").header("Authorization", medico))
                .andExpect(jsonPath("$.itens[0].atleta.id").value(joao.id().toString()))
                .andExpect(jsonPath("$.itens[0].estado").value("SUSPENSO"))
                .andExpect(jsonPath("$.itens[0].jogosDeSuspensao").value(1))
                .andExpect(jsonPath("$.itens[0].amarelos").value(3))
                .andExpect(jsonPath("$.itens[0].amarelosParaSuspensao").value(3));
        mvc.perform(get("/api/v1/atletas?status=SUSPENSO").header("Authorization", medico))
                .andExpect(jsonPath("$.totalItens").value(1));

        // Encerrar o jogo seguinte cumpre a suspensão.
        encerrar(3);
        statusDoJoao().andExpect(jsonPath("$.status").value("APTO"));
        mvc.perform(get("/api/v1/disciplina?competicaoId=" + liga.id()).header("Authorization", medico))
                .andExpect(jsonPath("$.itens[0].estado").value("REGULAR"))
                .andExpect(jsonPath("$.itens[0].amarelosAcumulados").value(0));
    }

    @Test
    void mudarORegulamentoDaCompeticaoMudaOResultadoSemMudarCodigo() throws Exception {
        for (int i = 0; i < 3; i++) {
            lancar(comissao, encerrar(i), joao, "AMARELO").andExpect(status().isCreated());
        }
        statusDoJoao().andExpect(jsonPath("$.status").value("SUSPENSO"));

        mvc.perform(put("/api/v1/competicoes/" + liga.id())
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","temporada":%d,"tipo":"PONTOS_CORRIDOS","amarelosParaSuspensao":4}""".formatted(liga.nome(), liga.temporada())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amarelosParaSuspensao").value(4))
                .andExpect(jsonPath("$.jogosPorVermelho").value(1));
        statusDoJoao().andExpect(jsonPath("$.status").value("PENDURADO"));
    }

    @Test
    void vermelhoGeraASuspensaoConfiguradaNaCompeticao() throws Exception {
        mvc.perform(put("/api/v1/competicoes/" + liga.id())
                        .header("Authorization", gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","temporada":%d,"tipo":"PONTOS_CORRIDOS","jogosPorVermelho":2}""".formatted(liga.nome(), liga.temporada())))
                .andExpect(status().isOk());
        lancar(comissao, encerrar(0), joao, "VERMELHO").andExpect(status().isCreated());
        encerrar(1);

        mvc.perform(get("/api/v1/disciplina").header("Authorization", medico))
                .andExpect(jsonPath("$.itens[0].estado").value("SUSPENSO"))
                .andExpect(jsonPath("$.itens[0].jogosDeSuspensao").value(1))
                .andExpect(jsonPath("$.itens[0].vermelhos").value(1));
        encerrar(2);
        statusDoJoao().andExpect(jsonPath("$.status").value("APTO"));
    }

    @Test
    void doisAmarelosNaPartidaSaoExpulsaoEDepoisDelaNaoHaMaisCartao() throws Exception {
        Partida p = encerrar(0);
        lancar(comissao, p, joao, "AMARELO").andExpect(status().isCreated());
        lancar(comissao, p, joao, "AMARELO").andExpect(status().isCreated());
        lancar(comissao, p, joao, "VERMELHO")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("expulso")));

        mvc.perform(get("/api/v1/disciplina").header("Authorization", medico))
                .andExpect(jsonPath("$.itens[0].estado").value("SUSPENSO"))
                .andExpect(jsonPath("$.itens[0].amarelosAcumulados").value(0));
        mvc.perform(get("/api/v1/partidas/" + p.id() + "/cartoes").header("Authorization", medico))
                .andExpect(jsonPath("$.totalItens").value(2));
    }

    @Test
    void cartaoSoEmPartidaDoClubeJaIniciadaEComAtletaDoClube() throws Exception {
        lancar(comissao, jogos.get(0), joao, "AMARELO")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("andamento ou encerrada")));

        Partida deOutros = cenario.novaPartida(
                liga, 1, BASE, rival.id(), cenario.novoTime().id());
        deOutros = cenario.resultado(deOutros, SituacaoPartida.EM_ANDAMENTO, ZERO);
        lancar(comissao, deOutros, joao, "AMARELO")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("não é do time do clube")));

        Clube outro = cenario.novoClube();
        Atleta deOutroClube = cenario.novoAtleta(outro.id(), "Atleta de Fora", Posicao.GOLEIRO);
        lancar(comissao, encerrar(0), deOutroClube, "AMARELO").andExpect(status().isBadRequest());

        // Outro clube não enxerga nem usa a partida.
        String gestorDoOutro = bearer(mvc, cenario.novoUsuario(outro.id(), Perfil.GESTOR));
        Atleta doOutro = cenario.novoAtleta(outro.id(), "Outro", Posicao.GOLEIRO);
        lancar(gestorDoOutro, jogos.get(0), doOutro, "AMARELO").andExpect(status().isNotFound());
    }

    @Test
    void removerCartaoDesfazASituacaoEOutroClubeNaoRemove() throws Exception {
        Cartao vermelho = cenario.novoCartao(encerrar(0), joao, TipoCartao.VERMELHO);
        statusDoJoao().andExpect(jsonPath("$.status").value("SUSPENSO"));

        String gestorDoOutro = bearer(mvc, cenario.novoUsuario(Perfil.GESTOR));
        mvc.perform(delete("/api/v1/cartoes/" + vermelho.id()).header("Authorization", gestorDoOutro))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/cartoes/" + vermelho.id()).header("Authorization", comissao))
                .andExpect(status().isNoContent());
        statusDoJoao().andExpect(jsonPath("$.status").value("APTO"));
    }

    @Test
    void historicoDoAtletaVemDoMaisRecente() throws Exception {
        cenario.novoCartao(encerrar(0), joao, TipoCartao.AMARELO);
        cenario.novoCartao(encerrar(1), joao, TipoCartao.VERMELHO);

        mvc.perform(get("/api/v1/atletas/" + joao.id() + "/cartoes").header("Authorization", medico))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItens").value(2))
                .andExpect(jsonPath("$.itens[0].tipo").value("VERMELHO"))
                .andExpect(jsonPath("$.itens[0].partida.rodada.numero").value(2))
                .andExpect(jsonPath("$.itens[1].minuto").doesNotExist());
    }
}
