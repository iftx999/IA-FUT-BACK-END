package br.com.gestaofutebol.calendario;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.CampeonatoCurto;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.ia.dominio.ExplicacaoRedigida;
import br.com.gestaofutebol.ia.dominio.IaIndisponivelException;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.IaProgramavel;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.time.Instant;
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

/**
 * T033 no campeonato curto, com a última rodada por jogar: Alvorada 6, Cruzeiro do Vale 9, Bandeirantes 5 e
 * Dragões 5. Faltam Dragões x Alvorada e Cruzeiro do Vale x Bandeirantes.
 */
@TesteDeIntegracao
class CenarioDaTabelaIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    IaProgramavel ia;

    Clube clube;
    Usuario gestor;
    Competicao liga;
    final Map<String, UUID> times = new HashMap<>();

    @BeforeEach
    void preparar() throws Exception {
        ia.limpar();
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        liga = cenario.novaCompeticao(clube.id());
        CampeonatoCurto campeonato = CampeonatoCurto.ler();
        for (String nome : campeonato.times()) {
            times.put(
                    nome,
                    nome.equals("Alvorada")
                            ? clube.timeId()
                            : cenario.novoTime().id());
        }
        for (CampeonatoCurto.JogoDoArquivo j : campeonato.jogos()) {
            Partida p = cenario.novaPartida(
                    liga, j.rodada(), j.dataHora(), times.get(j.mandante()), times.get(j.visitante()));
            if (j.rodada() < 6) {
                cenario.resultado(p, SituacaoPartida.ENCERRADA, new Placar(j.golsMandante(), j.golsVisitante()));
            }
        }
        regras("\"VITORIAS\",\"SALDO_DE_GOLS\",\"GOLS_PRO\",\"CONFRONTO_DIRETO\"");
    }

    private void regras(String criterios) throws Exception {
        mvc.perform(put("/api/v1/competicoes/" + liga.id() + "/regras-classificacao")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"criterios\":[" + criterios + "],\"zonas\":["
                                + "{\"inicio\":1,\"fim\":1,\"nome\":\"Campeão\",\"cor\":\"PRINCIPAL\"},"
                                + "{\"inicio\":4,\"fim\":4,\"nome\":\"Rebaixamento\",\"cor\":\"PERIGO\"}]}"))
                .andExpect(status().isOk());
    }

    private ResultActions obter(String consulta) throws Exception {
        return mvc.perform(get("/api/v1/competicoes/" + liga.id() + "/cenario" + consulta)
                .header("Authorization", bearer(mvc, gestor)));
    }

    private ResultActions explicar(Usuario quem) throws Exception {
        return mvc.perform(post("/api/v1/competicoes/" + liga.id() + "/cenario/explicacao")
                .header("Authorization", bearer(mvc, quem)));
    }

    @Test
    void ultimaRodadaDoCampeonatoCurto() throws Exception {
        // Vencendo, o Alvorada iguala os 9 pontos e as 2 vitórias do Cruzeiro do Vale (se ele perder): saldo decide.
        obter("")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calendarioCompleto").value(true))
                .andExpect(jsonPath("$.motivo").isEmpty())
                .andExpect(jsonPath("$.calculo.pontos").value(6))
                .andExpect(jsonPath("$.calculo.pontosMaximos").value(9))
                .andExpect(jsonPath("$.calculo.jogosRestantes").value(1))
                .andExpect(jsonPath("$.calculo.posicaoFinal.melhor").value(1))
                .andExpect(jsonPath("$.calculo.posicaoFinal.pior").value(4))
                .andExpect(jsonPath("$.calculo.posicaoFinal.exata").value(true))
                .andExpect(jsonPath("$.calculo.metas[*].situacao", contains("POSSIVEL", "POSSIVEL")))
                .andExpect(jsonPath("$.calculo.metas[0].semChanceAbaixoDe").value(9))
                .andExpect(jsonPath("$.calculo.metas[0].garantemAPartirDe").isEmpty())
                .andExpect(jsonPath("$.calculo.metas[1].garantemAPartirDe").value(7))
                .andExpect(jsonPath("$.calculo.passos", hasSize(3)))
                .andExpect(jsonPath("$.calculo.passos[0].situacoes", contains("POSSIVEL", "GARANTIDO")))
                .andExpect(jsonPath("$.calculo.passos[1].situacoes", contains("IMPOSSIVEL", "GARANTIDO")))
                .andExpect(jsonPath("$.calculo.passos[2].situacoes", contains("IMPOSSIVEL", "POSSIVEL")))
                .andExpect(jsonPath("$.calculo.proximos[0].mandante").value(false));
    }

    @Test
    void mudarODesempateMudaOCenario() throws Exception {
        // O Cruzeiro do Vale venceu e empatou com o Alvorada: no confronto direto, o título fica impossível.
        regras("\"CONFRONTO_DIRETO\",\"SALDO_DE_GOLS\"");
        obter("")
                .andExpect(jsonPath("$.calculo.metas[0].situacao").value("IMPOSSIVEL"))
                .andExpect(jsonPath("$.calculo.posicaoFinal.melhor").value(2));
    }

    @Test
    void calendarioIncompletoNaoAfirmaNada() throws Exception {
        Competicao outra = cenario.novaCompeticao(clube.id());
        cenario.novaPartida(outra, 1, Instant.parse("2026-12-20T19:00:00Z"), clube.timeId(), times.get("Dragões"));
        cenario.novaPartida(
                outra,
                1,
                Instant.parse("2026-12-20T21:00:00Z"),
                times.get("Bandeirantes"),
                times.get("Cruzeiro do Vale"));
        String caminho = "/api/v1/competicoes/" + outra.id() + "/cenario";
        mvc.perform(get(caminho).header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.calendarioCompleto").value(false))
                .andExpect(jsonPath("$.motivo").value("CALENDARIO_INCOMPLETO"))
                .andExpect(jsonPath("$.calculo").isEmpty());
        mvc.perform(post(caminho + "/explicacao").header("Authorization", bearer(mvc, gestor)))
                .andExpect(status().isConflict());
        mvc.perform(get(caminho + "?calendarioConferido=true").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.motivo").isEmpty())
                .andExpect(jsonPath("$.calculo.metas", hasSize(0)))
                .andExpect(jsonPath("$.calculo.posicaoFinal.pior").value(4));

        Competicao vazia = cenario.novaCompeticao(clube.id());
        mvc.perform(get("/api/v1/competicoes/" + vazia.id() + "/cenario").header("Authorization", bearer(mvc, gestor)))
                .andExpect(jsonPath("$.motivo").value("CLUBE_SEM_JOGOS"));
    }

    @Test
    void explicacaoSoSaiSeBaterComOCalculo() throws Exception {
        explicar(gestor)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versaoPrompt").value("explicar-cenario@v1"))
                .andExpect(jsonPath("$.paragrafos[0].baseadoEm", hasSize(1)));
        // Mesmo cálculo: não paga de novo.
        explicar(gestor).andExpect(status().isOk());
        assertThat(ia.pedidosDeExplicacao()).hasSize(1);

        // Cálculo novo e resposta com número inventado: nada é mostrado nem guardado.
        mvc.perform(put("/api/v1/competicoes/" + liga.id() + "/regras-classificacao")
                        .header("Authorization", bearer(mvc, gestor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"criterios\":[\"VITORIAS\"],\"zonas\":["
                                + "{\"inicio\":1,\"fim\":2,\"nome\":\"Acesso\",\"cor\":\"PRINCIPAL\"}]}"))
                .andExpect(status().isOk());
        ia.explicarCom(p -> new ExplicacaoRedigida(
                List.of(new ExplicacaoRedigida.Paragrafo("O time tem 73 pontos.", List.of("c1"))), "x", "v", 1));
        explicar(gestor).andExpect(status().isBadGateway());
        explicar(gestor).andExpect(status().isBadGateway());
        assertThat(ia.pedidosDeExplicacao()).hasSize(3);

        ia.explicarCom(p -> {
            throw new IaIndisponivelException("fora do ar");
        });
        explicar(gestor).andExpect(status().isServiceUnavailable());
        obter("").andExpect(status().isOk());
    }

    @Test
    void outroClubeNaoVe() throws Exception {
        Clube outro = cenario.novoClube();
        Usuario intruso = cenario.novoUsuario(outro.id(), Perfil.GESTOR);
        explicar(intruso).andExpect(status().isNotFound());
        explicar(cenario.novoUsuario(clube.id(), Perfil.MEDICO)).andExpect(status().isForbidden());
    }
}
