package br.com.gestaofutebol.identidade.adaptadores;

import br.com.gestaofutebol.clube.aplicacao.ProvisionamentoDeClube;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Dados de desenvolvimento, só no perfil "local": dois clubes fictícios, cada um com um GESTOR, para
 * testar o isolamento à mão, e no Clube Local um usuário de cada outro perfil (ex.: medico@local.dev),
 * para testar as permissões. Senha comum vem de {@code gf.seed.senha}.
 */
@Component
@Profile("local")
class SemeadorLocal implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SemeadorLocal.class);

    private final ProvisionamentoDeClube provisionamento;
    private final Usuarios usuarios;
    private final CodificadorDeSenha codificador;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final String senha;
    private final Times times;
    private final String clubeReal;
    private final Serie serieDoClubeReal;

    SemeadorLocal(
            ProvisionamentoDeClube provisionamento,
            Usuarios usuarios,
            CodificadorDeSenha codificador,
            ContextoDeClube contexto,
            TransactionTemplate transacao,
            @Value("${gf.seed.senha}") String senha,
            Times times,
            @Value("${gf.seed.clube-real:}") String clubeReal,
            @Value("${gf.seed.clube-real-serie:A}") Serie serieDoClubeReal) {
        this.provisionamento = provisionamento;
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.contexto = contexto;
        this.transacao = transacao;
        this.senha = senha;
        this.times = times;
        this.clubeReal = clubeReal == null ? "" : clubeReal.trim();
        this.serieDoClubeReal = serieDoClubeReal;
    }

    @Override
    public void run(ApplicationArguments args) {
        UUID local = semear("Clube Local", "LOC", Serie.A, "gestor@local.dev");
        semear("Clube Visitante", "VIS", Serie.B, "gestor@visitante.dev");
        usuario(local, "Médica Local", "medico@local.dev", Perfil.MEDICO);
        usuario(local, "Comissão Local", "comissao@local.dev", Perfil.COMISSAO_TECNICA);
        usuario(local, "Preparação Local", "preparacao@local.dev", Perfil.PREPARACAO_FISICA);
        usuario(local, "Analista Local", "analista@local.dev", Perfil.ANALISTA);
        if (!clubeReal.isEmpty()) {
            semearClubeReal(clubeReal, serieDoClubeReal);
        }
    }

    /**
     * Clube ligado a um time real do cadastro (ex.: SEED_CLUBE_REAL=Fortaleza), para ver a importação de
     * uma fonte de verdade reconhecer os jogos do clube. Usuários: gestor@, analista@ e comissao@ seguidos
     * do nome do time sem acento (ex.: gestor@fortaleza.dev).
     */
    private void semearClubeReal(String nomeDoTime, Serie serie) {
        String dominio = TextoDeBusca.normalizar(nomeDoTime).replaceAll("[^a-z0-9]", "") + ".dev";
        UUID clubeId = usuarios.paraAutenticacaoPorEmail("gestor@" + dominio)
                .map(u -> u.clubeId())
                .orElseGet(() -> {
                    Time time =
                            times.buscar(TextoDeBusca.normalizar(nomeDoTime), new PedidoPagina(0, 50)).itens().stream()
                                    .filter(t -> TextoDeBusca.normalizar(t.nome())
                                            .equals(TextoDeBusca.normalizar(nomeDoTime)))
                                    .findFirst()
                                    .orElseThrow(() -> new IllegalStateException(
                                            "SEED_CLUBE_REAL: o time '" + nomeDoTime + "' não está no cadastro"));
                    Clube clube = provisionamento.provisionar(time.id(), time.nome(), serie);
                    log.info("Seed local: clube '{}' ligado ao time do cadastro", time.nome());
                    return clube.id();
                });
        usuario(clubeId, "Gestor " + nomeDoTime, "gestor@" + dominio, Perfil.GESTOR);
        usuario(clubeId, "Analista " + nomeDoTime, "analista@" + dominio, Perfil.ANALISTA);
        usuario(clubeId, "Comissão " + nomeDoTime, "comissao@" + dominio, Perfil.COMISSAO_TECNICA);
    }

    /** Clube com um GESTOR; devolve o id (do clube já existente, se o gestor já foi semeado). */
    private UUID semear(String nome, String sigla, Serie serie, String email) {
        var existente = usuarios.paraAutenticacaoPorEmail(email);
        if (existente.isPresent()) {
            return existente.get().clubeId();
        }
        Clube clube = provisionamento.provisionar(nome, sigla, nome, serie);
        usuario(clube.id(), "Gestor " + nome, email, Perfil.GESTOR);
        log.info("Seed local: clube '{}' com GESTOR {}", nome, email);
        return clube.id();
    }

    private void usuario(UUID clubeId, String nome, String email, Perfil perfil) {
        if (usuarios.paraAutenticacaoPorEmail(email).isPresent()) {
            return;
        }
        contexto.executarComo(
                clubeId,
                () -> transacao.execute(status ->
                        usuarios.salvar(Usuario.novo(clubeId, nome, email, codificador.codificar(senha), perfil))));
        log.info("Seed local: usuário {} ({})", email, perfil);
    }
}
