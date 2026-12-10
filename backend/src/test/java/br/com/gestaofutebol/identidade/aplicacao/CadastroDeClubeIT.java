package br.com.gestaofutebol.identidade.aplicacao;

import static br.com.gestaofutebol.suporte.Autenticacao.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.identidade.aplicacao.CadastroDeClube.ClubeCriado;
import br.com.gestaofutebol.identidade.aplicacao.CadastroDeClube.Pedido;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import br.com.gestaofutebol.suporte.CaixaDeEmail;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Clube novo com o primeiro gestor convidado, tudo ou nada (T038). */
@TesteDeIntegracao
class CadastroDeClubeIT {

    @Autowired
    CadastroDeClube cadastro;

    @Autowired
    SenhaServico senhas;

    @Autowired
    Usuarios usuarios;

    @Autowired
    Cenario cenario;

    @Autowired
    CaixaDeEmail caixa;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    MockMvc mvc;

    @Test
    void criaOClubeDoCadastroEOGestorEntraPeloConvite() throws Exception {
        Time time = cenario.novoTime();
        String email = novoEmail();

        ClubeCriado criado =
                cadastro.criar(new Pedido(time.nome().toUpperCase(), null, "Meu Clube", Serie.B, "Ana Lima", email));

        assertThat(criado.emailEnviado()).isTrue();
        assertThat(caixa.aguardar(email, 1).getFirst().texto())
                .contains("Meu Clube", criado.convite().endereco());
        String valor = criado.convite().endereco().split("#")[1];
        senhas.definirPeloLink(valor, "uma frase comprida");
        status().isOk().match(login(mvc, email, "uma frase comprida"));
        var gestor = usuarios.paraAutenticacaoPorEmail(email).orElseThrow();
        assertThat(gestor.perfil()).isEqualTo(Perfil.GESTOR);
        assertThat(gestor.clubeId()).isEqualTo(criado.clubeId());
        assertThat(criado.toString()).doesNotContain(valor);
    }

    @Test
    void criaTimeNovoQuandoHaSigla() {
        String nome = "Time Novo " + UUID.randomUUID();
        assertThat(cadastro.criar(new Pedido(nome, "TNV", null, Serie.A, "Ana", novoEmail()))
                        .nome())
                .isEqualTo(nome);
        assertThatThrownBy(() -> cadastro.criar(new Pedido(nome, "TNV", null, Serie.A, "Ana", novoEmail())))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("não informe a sigla");
    }

    @Test
    void recusaTimeDesconhecidoComSugestao() {
        Time time = cenario.novoTime();
        String parte = time.nome().substring(0, time.nome().length() - 1);
        assertThatThrownBy(() -> cadastro.criar(new Pedido(parte, null, null, Serie.A, "Ana", novoEmail())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(time.nome())
                .hasMessageContaining("sigla");
    }

    @Test
    void recusaNaoDeixaNadaPelaMetade() {
        Time time = cenario.novoTime();
        cadastro.criar(new Pedido(time.nome(), null, null, Serie.A, "Ana", novoEmail()));
        String email = novoEmail();
        assertThatThrownBy(() -> cadastro.criar(new Pedido(time.nome(), null, null, Serie.A, "Bia", email)))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("já tem um clube");
        assertThat(usuarios.paraAutenticacaoPorEmail(email)).isEmpty();

        String emailUsado = cenario.novoUsuario(Perfil.MEDICO).email();
        String timeNovo = "Time Nunca Criado " + UUID.randomUUID();
        assertThatThrownBy(() -> cadastro.criar(new Pedido(timeNovo, "TNC", null, Serie.A, "Bia", emailUsado)))
                .isInstanceOf(ConflitoException.class);
        assertThat(jdbc.queryForObject("select count(*) from time_futebol where nome = ?", Integer.class, timeNovo))
                .isZero();
    }

    private static String novoEmail() {
        return "gestor-" + UUID.randomUUID() + "@teste.dev";
    }
}
