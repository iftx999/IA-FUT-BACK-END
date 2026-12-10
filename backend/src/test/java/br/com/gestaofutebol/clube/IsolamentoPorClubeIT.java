package br.com.gestaofutebol.clube;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;

/** Dois clubes, dois gestores: nenhum vê nem altera dados do outro, pela API ou direto no banco. */
@TesteDeIntegracao
class IsolamentoPorClubeIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JwtEncoder codificadorJwt;

    Clube clubeA;
    Clube clubeB;
    Usuario gestorA;
    Usuario gestorB;
    Usuario medicoB;

    @BeforeEach
    void doisClubes() {
        clubeA = cenario.novoClube();
        clubeB = cenario.novoClube();
        gestorA = cenario.novoUsuario(clubeA.id(), Perfil.GESTOR);
        gestorB = cenario.novoUsuario(clubeB.id(), Perfil.GESTOR);
        medicoB = cenario.novoUsuario(clubeB.id(), Perfil.MEDICO);
    }

    @Nested
    class PelaApi {

        @Test
        void listaDeUsuariosTrazSoOProprioClube() throws Exception {
            mvc.perform(get("/api/v1/usuarios").header("Authorization", bearer(mvc, gestorA)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalItens").value(1))
                    .andExpect(jsonPath("$.itens[0].id").value(gestorA.id().toString()));
        }

        @Test
        void forcarIdDeOutroClubeNaUrlDevolve404() throws Exception {
            mvc.perform(get("/api/v1/usuarios/" + medicoB.id()).header("Authorization", bearer(mvc, gestorA)))
                    .andExpect(status().isNotFound());
            mvc.perform(get("/api/v1/usuarios/" + UUID.randomUUID()).header("Authorization", bearer(mvc, gestorA)))
                    .andExpect(status().isNotFound());
        }

        @Test
        void cadaGestorVeEEditaSoOProprioClube() throws Exception {
            mvc.perform(get("/api/v1/clube").header("Authorization", bearer(mvc, gestorA)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(clubeA.id().toString()))
                    .andExpect(jsonPath("$.time.sigla").isNotEmpty());

            mvc.perform(put("/api/v1/clube")
                            .header("Authorization", bearer(mvc, gestorA))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nome\":\"  Novo Nome A \",\"serie\":\"B\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nome").value("Novo Nome A"))
                    .andExpect(jsonPath("$.serie").value("B"));

            mvc.perform(get("/api/v1/clube").header("Authorization", bearer(mvc, gestorB)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(clubeB.id().toString()))
                    .andExpect(jsonPath("$.nome").value(clubeB.nome()))
                    .andExpect(jsonPath("$.serie").value("A"));
        }

        @Test
        void edicaoInvalidaDevolve400() throws Exception {
            mvc.perform(put("/api/v1/clube")
                            .header("Authorization", bearer(mvc, gestorA))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nome\":\" \",\"serie\":\"C\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void tokenSemClubeNaoRetornaDadosDeNegocio() throws Exception {
            Instant agora = Instant.now();
            String semClube = codificadorJwt
                    .encode(JwtEncoderParameters.from(
                            JwsHeader.with(MacAlgorithm.HS256).build(),
                            JwtClaimsSet.builder()
                                    .issuer("gestao-futebol")
                                    .subject(gestorA.id().toString())
                                    .issuedAt(agora)
                                    .expiresAt(agora.plus(5, ChronoUnit.MINUTES))
                                    .claim("perfil", "GESTOR")
                                    .build()))
                    .getTokenValue();
            mvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + semClube))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/clube").header("Authorization", "Bearer " + semClube))
                    .andExpect(status().isForbidden());
        }
    }

    /** Consultas SQL cruas, sem nenhum filtro da aplicação: só a RLS protege. */
    @Nested
    class DiretoNoBanco {

        @Test
        void leituraSemFiltroSoEnxergaOClubeDoContexto() {
            Integer usuarios = cenario.noClube(
                    clubeA.id(), () -> jdbc.queryForObject("select count(*) from usuario", Integer.class));
            Integer clubes = cenario.noClube(
                    clubeA.id(), () -> jdbc.queryForObject("select count(*) from clube", Integer.class));
            Integer usuariosDeB = cenario.noClube(
                    clubeA.id(),
                    () -> jdbc.queryForObject(
                            "select count(*) from usuario where clube_id = ?", Integer.class, clubeB.id()));

            assertThat(usuarios).isEqualTo(1);
            assertThat(clubes).isEqualTo(1);
            assertThat(usuariosDeB).isZero();
        }

        @Test
        void escritaEExclusaoNoOutroClubeNaoAfetamNada() {
            int alterados = cenario.noClube(
                    clubeA.id(), () -> jdbc.update("update usuario set nome = 'invasor' where id = ?", medicoB.id()));
            int excluidos = cenario.noClube(
                    clubeA.id(), () -> jdbc.update("delete from usuario where clube_id = ?", clubeB.id()));
            int clubeAlterado = cenario.noClube(
                    clubeA.id(), () -> jdbc.update("update clube set nome = 'invasor' where id = ?", clubeB.id()));

            assertThat(alterados).isZero();
            assertThat(excluidos).isZero();
            assertThat(clubeAlterado).isZero();
            String nome = cenario.noClube(
                    clubeB.id(),
                    () -> jdbc.queryForObject("select nome from usuario where id = ?", String.class, medicoB.id()));
            assertThat(nome).isNotEqualTo("invasor");
        }

        @Test
        void naoDaParaInserirNemMoverLinhaParaOutroClube() {
            assertThatThrownBy(() -> cenario.noClube(
                            clubeA.id(),
                            () -> jdbc.update(
                                    "insert into usuario (id, clube_id, nome, email, senha_hash, perfil) "
                                            + "values (?, ?, 'x', ?, 'h', 'GESTOR')",
                                    UUID.randomUUID(),
                                    clubeB.id(),
                                    UUID.randomUUID() + "@x.dev")))
                    .rootCause()
                    .hasMessageContaining("row-level security");
            assertThatThrownBy(() -> cenario.noClube(
                            clubeA.id(),
                            () -> jdbc.update(
                                    "update usuario set clube_id = ? where id = ?", clubeB.id(), gestorA.id())))
                    .rootCause()
                    .hasMessageContaining("row-level security");
        }

        @Test
        void semContextoNenhumaLinhaDeNegocioEhVisivel() {
            Integer usuarios =
                    cenario.semClube(() -> jdbc.queryForObject("select count(*) from usuario", Integer.class));
            Integer clubes = cenario.semClube(() -> jdbc.queryForObject("select count(*) from clube", Integer.class));
            int alterados = cenario.semClube(() -> jdbc.update("update usuario set nome = 'x'"));

            assertThat(usuarios).isZero();
            assertThat(clubes).isZero();
            assertThat(alterados).isZero();
        }

        @Test
        void contextoNaoVazaParaATransacaoSeguinteNaMesmaConexao() {
            for (int i = 0; i < 20; i++) {
                cenario.noClube(clubeA.id(), () -> jdbc.queryForObject("select 1", Integer.class));
                String residuo = cenario.semClube(() -> jdbc.queryForObject(
                        "select coalesce(current_setting('app.clube_id', true), '')", String.class));
                assertThat(residuo).isEmpty();
            }
        }
    }
}
