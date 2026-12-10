package br.com.gestaofutebol.suporte;

import br.com.gestaofutebol.calendario.aplicacao.CompeticaoServico;
import br.com.gestaofutebol.calendario.aplicacao.DadosDaPartida;
import br.com.gestaofutebol.calendario.aplicacao.PartidaServico;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.clube.aplicacao.ProvisionamentoDeClube;
import br.com.gestaofutebol.clube.aplicacao.TimeServico;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.disciplina.aplicacao.DisciplinaServico;
import br.com.gestaofutebol.disciplina.dominio.Cartao;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import br.com.gestaofutebol.elenco.aplicacao.ElencoServico;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Contrato;
import br.com.gestaofutebol.elenco.dominio.Contratos;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import br.com.gestaofutebol.medico.dominio.Lesao;
import br.com.gestaofutebol.medico.dominio.Lesoes;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.transaction.support.TransactionTemplate;

/** Monta dados de teste respeitando o isolamento: tudo é gravado no contexto do clube certo. */
@TestComponent
public class Cenario {

    public static final String SENHA_PADRAO = "senha-de-teste-123";

    private final ProvisionamentoDeClube provisionamento;
    private final Usuarios usuarios;
    private final CodificadorDeSenha codificador;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final ElencoServico elenco;
    private final Contratos contratos;
    private final TimeServico times;
    private final CompeticaoServico competicoes;
    private final PartidaServico partidas;
    private final DisciplinaServico disciplina;
    private final Lesoes lesoes;

    Cenario(
            ProvisionamentoDeClube provisionamento,
            Usuarios usuarios,
            CodificadorDeSenha codificador,
            ContextoDeClube contexto,
            TransactionTemplate transacao,
            ElencoServico elenco,
            Contratos contratos,
            TimeServico times,
            CompeticaoServico competicoes,
            PartidaServico partidas,
            DisciplinaServico disciplina,
            Lesoes lesoes) {
        this.provisionamento = provisionamento;
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.contexto = contexto;
        this.transacao = transacao;
        this.elenco = elenco;
        this.contratos = contratos;
        this.times = times;
        this.competicoes = competicoes;
        this.partidas = partidas;
        this.disciplina = disciplina;
        this.lesoes = lesoes;
    }

    /** Time adversário novo, com nome único. */
    public Time novoTime() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        return times.cadastrar("Adversário " + sufixo, "A" + sufixo.substring(0, 3));
    }

    public Competicao novaCompeticao(UUID clubeId) {
        return novaCompeticao(clubeId, TipoCompeticao.PONTOS_CORRIDOS);
    }

    public Competicao novaCompeticao(UUID clubeId, TipoCompeticao tipo) {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        return contexto.executarComo(
                clubeId,
                () -> competicoes.cadastrar(
                        "Competição " + sufixo, null, Year.now(Calendario.FUSO).getValue(), tipo));
    }

    public Partida novaPartida(Competicao competicao, int rodada, Instant dataHora, UUID mandanteId, UUID visitanteId) {
        return contexto.executarComo(
                competicao.clubeId(),
                () -> partidas.lancar(
                                new DadosDaPartida(competicao.id(), rodada, null, dataHora, mandanteId, visitanteId))
                        .partida());
    }

    /** Muda situação e placar da partida (ex.: encerrar para cumprir suspensão). */
    public Partida resultado(Partida partida, SituacaoPartida situacao, Placar placar) {
        return contexto.executarComo(
                partida.clubeId(),
                () -> partidas.registrarResultado(partida.id(), situacao, placar)
                        .partida());
    }

    public Cartao novoCartao(Partida partida, Atleta atleta, TipoCartao tipo) {
        return contexto.executarComo(
                partida.clubeId(),
                () -> disciplina.lancar(partida.id(), atleta.id(), tipo, null).cartao());
    }

    /** Lesão ATIVA de hoje, gravada direto pela porta (o serviço exige o perfil MEDICO). */
    public Lesao novaLesao(Atleta atleta, String tipo) {
        LocalDate hoje = LocalDate.now(Calendario.FUSO);
        return noClube(
                atleta.clubeId(),
                () -> lesoes.salvar(Lesao.registrar(atleta.clubeId(), atleta.id(), tipo, hoje, null, hoje)));
    }

    public Clube novoClube() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        return provisionamento.provisionar("Time " + sufixo, "T" + sufixo.substring(0, 4), "Clube " + sufixo, Serie.A);
    }

    public Usuario novoUsuario(UUID clubeId, Perfil perfil) {
        String email = perfil.name().toLowerCase() + "-" + UUID.randomUUID() + "@teste.dev";
        return salvar(Usuario.novo(clubeId, "Usuário " + perfil, email, codificador.codificar(SENHA_PADRAO), perfil));
    }

    /** Usuário de um clube novo, criado só para ele. */
    public Usuario novoUsuario(Perfil perfil) {
        return novoUsuario(novoClube().id(), perfil);
    }

    public Atleta novoAtleta(UUID clubeId, String nome, Posicao posicao) {
        return contexto.executarComo(
                clubeId,
                () -> elenco.cadastrar(nome, posicao, LocalDate.of(2000, 5, 10)).atleta());
    }

    public Contrato novoContrato(Atleta atleta, LocalDate inicio, LocalDate fim) {
        return noClube(atleta.clubeId(), () -> contratos.salvar(Contrato.novo(atleta, inicio, fim)));
    }

    public Usuario salvar(Usuario usuario) {
        return noClube(usuario.clubeId(), () -> usuarios.salvar(usuario));
    }

    /** Executa numa transação com o clube no contexto (como faria uma requisição autenticada). */
    public <T> T noClube(UUID clubeId, Supplier<T> acao) {
        return contexto.executarComo(clubeId, () -> transacao.execute(status -> acao.get()));
    }

    /** Executa numa transação sem nenhum clube no contexto. */
    public <T> T semClube(Supplier<T> acao) {
        return transacao.execute(status -> acao.get());
    }
}
