package br.com.gestaofutebol.privacidade;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

/** T040: cópia dos dados do atleta e pedidos sobre os próprios dados. */
@TesteDeIntegracao
class PrivacidadeIT {

    private static final String DIAGNOSTICO = "Diagnóstico sigiloso " + UUID.randomUUID();
    private static final LocalDate HOJE = LocalDate.now(Calendario.FUSO);

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    JdbcTemplate jdbc;

    Clube clube;
    String gestor;
    String medico;
    Atleta joao;

    @BeforeEach
    void preparar() throws Exception {
        clube = cenario.novoClube();
        gestor = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.GESTOR));
        medico = bearer(mvc, cenario.novoUsuario(clube.id(), Perfil.MEDICO));
        joao = cenario.novoAtleta(clube.id(), "João Pedro", Posicao.LATERAL_DIREITO);
    }

    private ResultActions registrar(Atleta atleta, String tipo, String detalhe, LocalDate recebidoEm) throws Exception {
        return mvc.perform(post("/api/v1/atletas/" + atleta.id() + "/pedidos-do-titular")
                .header("Authorization", gestor)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":\"%s\",\"recebidoEm\":\"%s\"%s}"
                        .formatted(tipo, recebidoEm, detalhe == null ? "" : ",\"detalhe\":\"" + detalhe + "\"")));
    }

    private ResultActions concluir(String token, String id, String situacao, String resposta) throws Exception {
        return mvc.perform(post("/api/v1/pedidos-do-titular/" + id + "/conclusao")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"situacao\":\"%s\",\"resposta\":\"%s\"}".formatted(situacao, resposta)));
    }

    private static String id(ResultActions acao) throws Exception {
        return JsonPath.read(
                acao.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    @Test
    void copiaTrazOsDadosDoAtletaSemNadaClinico() throws Exception {
        Time adversario = cenario.novoTime();
        var competicao = cenario.novaCompeticao(clube.id());
        var partida = cenario.novaPartida(
                competicao, 1, Instant.parse("2026-03-01T19:00:00Z"), clube.timeId(), adversario.id());
        cenario.resultado(partida, SituacaoPartida.ENCERRADA, new Placar(1, 0));
        Atleta outro = cenario.novoAtleta(clube.id(), "Outro Atleta", Posicao.GOLEIRO);
        cenario.novoContrato(joao, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31));
        cenario.novoCartao(partida, joao, TipoCartao.AMARELO);
        cenario.novoCartao(partida, outro, TipoCartao.VERMELHO);
        gravarNosOutrosModulos(partida.id(), outro);
        cenario.novaLesao(joao, DIAGNOSTICO);
        mvc.perform(get("/api/v1/atletas/" + joao.id() + "/lesoes").header("Authorization", medico))
                .andExpect(status().isOk())
                .andExpect(contem(DIAGNOSTICO));

        String corpo = mvc.perform(
                        get("/api/v1/atletas/" + joao.id() + "/dados-pessoais").header("Authorization", gestor))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.atletaNome").value("João Pedro"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        String jogo = linhas(corpo, "Cartões").getFirst().getFirst();
        assertThat(linhas(corpo, "Cadastro").getFirst())
                .startsWith("João Pedro", "Lateral direito", "10/05/2000", "Ativo");
        assertThat(linhas(corpo, "Contrato").getFirst()).startsWith("01/01/2026", "31/12/2027");
        assertThat(linhas(corpo, "Cartões")).hasSize(1).first().satisfies(l -> {
            assertThat(l.getFirst()).contains(adversario.nome());
            assertThat(l.get(2)).isEqualTo("Amarelo");
        });
        assertThat(linhas(corpo, "Escalações"))
                .containsExactly(List.of(jogo, "01/03/2026 16:00", "4-3-3", "Titular", "A (do jogo)", "1"));
        assertThat(linhas(corpo, "Carga de treino"))
                .containsExactly(List.of("02/03/2026", "1", "60", "300,50", "7", "Manual"));
        assertThat(linhas(corpo, "Substituições")).containsExactly(List.of(jogo, "01/03/2026 16:00", "70", "Saiu"));
        assertThat(linhas(corpo, "Nível de fadiga").getFirst()).startsWith("Média");
        assertThat(linhas(corpo, "Avisos enviados à equipe"))
                .contains(List.of("02/03/2026 09:00", "Fadiga média", "João Pedro subiu para média.", "2"));
        assertThat(linhas(corpo, "Identificação em fontes externas"))
                .containsExactly(List.of("Fonte da cópia", "J. Pedro", "9001", "02/03/2026 09:00"));
        assertThat(linhas(corpo, "Publicado por terceiros"))
                .containsExactly(List.of(
                        "02/03/2026 09:00", "Fonte da cópia", "João Pedro volta ao time", "Não confirmado", "—"));
        assertThat(linhas(corpo, "Pedidos sobre os próprios dados")).isEmpty();
        assertThat(linhas(corpo, "Leituras do prontuário")).hasSize(1);
        assertThat(corpo).doesNotContain(DIAGNOSTICO).doesNotContain("Outro Atleta");
        assertThat(JsonPath.<List<String>>read(corpo, "$.foraDaCopia"))
                .anyMatch(t -> t.contains("departamento médico"));
    }

    /** Uma linha em cada módulo que guarda dado de atleta, direto no banco: aqui só importa a leitura. */
    private void gravarNosOutrosModulos(UUID partida, Atleta outro) {
        cenario.noClube(clube.id(), () -> {
            UUID c = clube.id();
            UUID a = joao.id();
            UUID escalacao = UUID.randomUUID();
            UUID fonte = UUID.randomUUID();
            UUID coleta = UUID.randomUUID();
            String quando = "timestamptz '2026-03-02 12:00Z'";
            jdbc.update(
                    "insert into escalacao (id, clube_id, partida_id, formacao, atualizada_em, versao, principal)"
                            + " values (?, ?, ?, '4-3-3', now(), 'A', true)",
                    escalacao,
                    c,
                    partida);
            jdbc.update("insert into escalacao_atleta values (?, ?, ?, true, 1)", escalacao, c, a);
            jdbc.update("insert into escalacao_seta values (?, ?, 0, ?, 'APOIO', 10, 10)", escalacao, c, a);
            jdbc.update(
                    "insert into carga_treino (id, clube_id, atleta_id, data, minutos, carga, pse, origem)"
                            + " values (?, ?, ?, '2026-03-02', 60, 300.5, 7, 'MANUAL')",
                    UUID.randomUUID(),
                    c,
                    a);
            jdbc.update(
                    "insert into substituicao values (?, ?, ?, 70, ?, ?)",
                    UUID.randomUUID(),
                    c,
                    partida,
                    a,
                    outro.id());
            jdbc.update(
                    "insert into fadiga_atleta values (?, ?, 'MEDIA', now())"
                            + " on conflict (atleta_id) do update set nivel = 'MEDIA'",
                    a,
                    c);
            // O mesmo aviso para as duas pessoas do clube.
            jdbc.update(
                    "insert into notificacao (id, clube_id, usuario_id, tipo, prioridade, atleta_id, chave, titulo,"
                            + " mensagem, painel, criada_em) select gen_random_uuid(), clube_id, id, 'FADIGA',"
                            + " 'ATENCAO', ?, 'copia', 'Fadiga média', 'João Pedro subiu para média.', true, " + quando
                            + " from usuario where clube_id = ?",
                    a,
                    c);
            jdbc.update(
                    "insert into fonte_dados (id, clube_id, nome, tipo, conector, peso_confianca, modo_uso,"
                            + " antecedencias_min) values (?, ?, 'Fonte da cópia', 'IMPRENSA', 'teste', 0.4,"
                            + " 'SO_ALERTAR', '{}')",
                    fonte,
                    c);
            jdbc.update(
                    "insert into equivalencia_externa (id, clube_id, fonte_id, tipo, id_externo, nome_na_fonte,"
                            + " entidade_id, situacao, automatica, criada_em)"
                            + " values (?, ?, ?, 'ATLETA', '9001', 'J. Pedro', ?, 'LIGADA', true, " + quando + ")",
                    UUID.randomUUID(),
                    c,
                    fonte,
                    a);
            jdbc.update(
                    "insert into coleta_bruta (id, clube_id, fonte_id, partida_id, antecedencia_min, status,"
                            + " iniciada_em, evento_publicado_em) values (?, ?, ?, ?, 60, 'FALHOU', now(), now())",
                    coleta,
                    c,
                    fonte,
                    partida);
            return jdbc.update(
                    "insert into fato_verificado (id, clube_id, tipo, chave_externa, valor, descricao, confianca,"
                            + " fonte_id, coleta_id, coletado_em, entidade_id, registrado_em, atualizado_em,"
                            + " referencia_em) values (?, ?, 'RETORNO', 'x', '{}', 'João Pedro volta ao time',"
                            + " 'RUMOR', ?, ?, now(), ?, now(), now(), " + quando + ")",
                    UUID.randomUUID(),
                    c,
                    fonte,
                    coleta,
                    a);
        });
    }

    private static ResultMatcher contem(String trecho) {
        return content().string(containsString(trecho));
    }

    private static List<List<String>> linhas(String corpo, String titulo) {
        List<Map<String, List<List<String>>>> secoes =
                JsonPath.read(corpo, "$.secoes[?(@.titulo == '" + titulo + "')]");
        assertThat(secoes).as("seção %s", titulo).hasSize(1);
        return secoes.getFirst().get("linhas");
    }

    @Test
    void pedidoGanhaPrazoVenceEGuardaAResposta() throws Exception {
        registrar(joao, "CORRECAO", "Nascimento errado", HOJE)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.prazo").value(HOJE.plusDays(15).toString()))
                .andExpect(jsonPath("$.vencido").value(false))
                .andExpect(jsonPath("$.resposta").doesNotExist());
        String antigo = id(registrar(joao, "ACESSO", null, HOJE.minusDays(16)));

        mvc.perform(get("/api/v1/pedidos-do-titular").header("Authorization", medico))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].id").value(antigo))
                .andExpect(jsonPath("$.itens[0].vencido").value(true))
                .andExpect(jsonPath("$.itens[0].atletaNome").value("João Pedro"));

        concluir(medico, antigo, "ATENDIDO", "x").andExpect(status().isForbidden());
        concluir(gestor, antigo, "ATENDIDO", "Cópia entregue em mãos")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("ATENDIDO"))
                .andExpect(jsonPath("$.vencido").value(false))
                .andExpect(jsonPath("$.concluidoPor").isNotEmpty());
        mvc.perform(get("/api/v1/pedidos-do-titular?abertos=false").header("Authorization", gestor))
                .andExpect(jsonPath("$.totalItens").value(1))
                .andExpect(jsonPath("$.itens[0].resposta").value("Cópia entregue em mãos"));
    }

    @Test
    void concluidoNaoMudaNemPelaAplicacaoNemPeloBanco() throws Exception {
        String pedido = id(registrar(joao, "ACESSO", null, HOJE));
        concluir(gestor, pedido, "RECUSADO", "Pedido repetido").andExpect(status().isOk());

        concluir(gestor, pedido, "ATENDIDO", "Mudei de ideia").andExpect(status().isConflict());
        for (String sql : List.of(
                "update pedido_do_titular set prazo = prazo + 30 where id = ?",
                "delete from pedido_do_titular where id = ?")) {
            assertThatThrownBy(() -> cenario.noClube(clube.id(), () -> jdbc.update(sql, UUID.fromString(pedido))))
                    .hasStackTraceContaining("permission denied");
        }
    }

    @Test
    void recusaPedidoInvalidoComMensagem() throws Exception {
        registrar(joao, "CORRECAO", null, HOJE)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("corrigir")));
        registrar(joao, "ACESSO", null, HOJE.plusDays(1)).andExpect(status().isBadRequest());
        String pedido = id(registrar(joao, "ACESSO", null, HOJE));
        concluir(gestor, pedido, "ABERTO", "x").andExpect(status().isBadRequest());
        concluir(gestor, pedido, "ATENDIDO", " ").andExpect(status().isBadRequest());
    }

    @Test
    void outroClubeNaoVeNada() throws Exception {
        String pedido = id(registrar(joao, "ACESSO", null, HOJE));
        String deFora = bearer(mvc, cenario.novoUsuario(Perfil.GESTOR));

        mvc.perform(get("/api/v1/atletas/" + joao.id() + "/dados-pessoais").header("Authorization", deFora))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Atleta não encontrado."));
        mvc.perform(get("/api/v1/pedidos-do-titular").header("Authorization", deFora))
                .andExpect(jsonPath("$.totalItens").value(0));
        concluir(deFora, pedido, "ATENDIDO", "x").andExpect(status().isNotFound());
    }
}
