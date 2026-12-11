package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.CanalEmail;
import br.com.gestaofutebol.identidade.dominio.TipoDeTokenDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokenDeSenha;
import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.TokensDeSenha;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cria e envia os links de definir senha. O valor vai depois do "#" do endereço: o navegador não o manda
 * ao servidor, então ele não aparece em log de acesso nem no cabeçalho Referer.
 */
@Component
public class LinksDeSenha {

    private static final Logger LOG = LoggerFactory.getLogger(LinksDeSenha.class);

    private final TokensDeSenha tokens;
    private final CanalEmail canal;
    private final PoliticaDeAcesso politica;
    private final Clock relogio;
    private final String urlDoApp;

    public LinksDeSenha(
            TokensDeSenha tokens,
            CanalEmail canal,
            PoliticaDeAcesso politica,
            Clock relogio,
            @Value("${gf.alertas.url-do-app}") String urlDoApp) {
        this.tokens = tokens;
        this.canal = canal;
        this.politica = politica;
        this.relogio = relogio;
        this.urlDoApp = urlDoApp.replaceAll("/+$", "");
    }

    /** Link recém-criado, a única vez em que o valor existe em claro. */
    public record Link(String endereco, Duration validade) {

        @Override
        public String toString() {
            return "Link[***]";
        }
    }

    public boolean emailDisponivel() {
        return canal.disponivel();
    }

    public void exigirEmail() {
        if (!canal.disponivel()) {
            throw new EmailIndisponivelException();
        }
    }

    /** Cria o link e encerra os anteriores do usuário. Chame dentro de uma transação. */
    public Link criar(Usuario usuario, TipoDeTokenDeSenha tipo) {
        Instant agora = relogio.instant();
        Duration validade =
                tipo == TipoDeTokenDeSenha.CONVITE ? politica.validadeDoConvite() : politica.validadeDaRecuperacao();
        String valor = TokenRenovacao.gerarValorBruto();
        tokens.encerrarDoUsuario(usuario.id(), agora);
        tokens.salvar(
                new TokenDeSenha(UUID.randomUUID(), usuario.id(), tipo, agora, agora.plus(validade)),
                TokenRenovacao.hashDe(valor));
        return new Link(urlDoApp + "/definir-senha#" + valor, validade);
    }

    /** @return falso se o servidor de e-mail recusou; o erro vai para o log sem o endereço nem o link */
    public boolean enviarConvite(Usuario usuario, String clube, Link link) {
        return enviar(usuario, "Seu acesso ao " + clube, """
                Olá, %s.

                Você foi convidado para usar o sistema de gestão do %s. Para começar, escolha sua senha:

                %s

                O link vale por %s e só funciona uma vez. Se você não esperava este convite, ignore este e-mail.
                """.formatted(
                        usuario.nome(), clube, link.endereco(), porExtenso(link.validade())));
    }

    public boolean enviarRecuperacao(Usuario usuario, Link link) {
        return enviar(usuario, "Definir uma nova senha", """
                Olá, %s.

                Recebemos um pedido para trocar a sua senha. Para escolher uma nova:

                %s

                O link vale por %s e só funciona uma vez. Se não foi você que pediu, ignore este e-mail: sua \
                senha continua a mesma.
                """.formatted(
                        usuario.nome(), link.endereco(), porExtenso(link.validade())));
    }

    public void avisarSenhaNova(Usuario usuario) {
        enviar(usuario, "Sua senha foi trocada", """
                Olá, %s.

                A senha do seu acesso acabou de ser trocada, e as sessões abertas em outros aparelhos foram \
                encerradas. Se não foi você, peça uma senha nova em %s/esqueci-a-senha e avise o gestor do clube.
                """.formatted(usuario.nome(), urlDoApp));
    }

    public void avisarDuasEtapas(Usuario usuario, boolean ativada) {
        enviar(usuario, "Verificação em duas etapas " + (ativada ? "ativada" : "desativada"), """
                Olá, %s.

                A verificação em duas etapas do seu acesso foi %s. Se não foi você nem o gestor do clube, troque a \
                sua senha em %s/esqueci-a-senha e avise o gestor.
                """.formatted(
                        usuario.nome(), ativada ? "ativada" : "desativada", urlDoApp));
    }

    private boolean enviar(Usuario usuario, String assunto, String corpo) {
        if (!canal.disponivel()) {
            return false;
        }
        try {
            canal.enviar(usuario.email(), assunto, corpo);
            return true;
        } catch (RuntimeException e) {
            LOG.warn(
                    "Falha ao enviar e-mail de acesso: usuario={} erro={}",
                    usuario.id(),
                    e.getClass().getSimpleName());
            return false;
        }
    }

    static String porExtenso(Duration validade) {
        if (validade.toHours() >= 48 && validade.toHours() % 24 == 0) {
            return validade.toDays() + " dias";
        }
        if (validade.toMinutes() >= 60 && validade.toMinutes() % 60 == 0) {
            return validade.toHours() == 1 ? "1 hora" : validade.toHours() + " horas";
        }
        return validade.toMinutes() == 1 ? "1 minuto" : validade.toMinutes() + " minutos";
    }
}
