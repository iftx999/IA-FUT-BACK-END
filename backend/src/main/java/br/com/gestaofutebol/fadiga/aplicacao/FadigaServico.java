package br.com.gestaofutebol.fadiga.aplicacao;

import br.com.gestaofutebol.carga.aplicacao.HistoricoDeCarga;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.fadiga.dominio.AvaliacaoDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.ConfiguracaoDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.ConfiguracoesDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.HistoricoDoAtleta;
import br.com.gestaofutebol.fadiga.dominio.MotorDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.RegraDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.RegrasDeFadigaAlteradas;
import br.com.gestaofutebol.identidade.aplicacao.ConsultaUsuarios;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fadiga por regras configuráveis (T017). Qualquer perfil vê o nível e o motivo (não é dado clínico;
 * aparece no campo tático). Preparação física e gestor editam as regras.
 */
@Service
public class FadigaServico {

    public record FadigaDoAtleta(UUID atletaId, AvaliacaoDeFadiga avaliacao) {}

    public record Avaliacoes(LocalDate referencia, boolean regrasSugeridas, List<FadigaDoAtleta> atletas) {}

    /** Configuração vigente, o nome de quem salvou (se salvou) e a sugestão do sistema. */
    public record Regras(ConfiguracaoDeFadiga configuracao, String atualizadaPorNome, List<RegraDeFadiga> sugestao) {}

    private final ConfiguracoesDeFadiga configuracoes;
    private final HistoricoDeCarga historico;
    private final ContextoDeClube contexto;
    private final Calendario calendario;
    private final PropriedadesDaFadiga propriedades;
    private final ConsultaUsuarios usuarios;
    private final PublicadorDeEventos eventos;
    private final Clock relogio;

    public FadigaServico(
            ConfiguracoesDeFadiga configuracoes,
            HistoricoDeCarga historico,
            ContextoDeClube contexto,
            Calendario calendario,
            PropriedadesDaFadiga propriedades,
            ConsultaUsuarios usuarios,
            PublicadorDeEventos eventos,
            Clock relogio) {
        this.configuracoes = configuracoes;
        this.historico = historico;
        this.contexto = contexto;
        this.calendario = calendario;
        this.propriedades = propriedades;
        this.usuarios = usuarios;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** Nível de cada atleta do elenco ativo na data (padrão: hoje), com os motivos. */
    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public Avaliacoes avaliar(LocalDate data) {
        LocalDate hoje = calendario.hoje();
        LocalDate referencia = data == null ? hoje : data;
        if (Math.abs(ChronoUnit.DAYS.between(hoje, referencia)) > propriedades.distanciaMaximaDias()) {
            throw new IllegalArgumentException(
                    "a data avaliada fica a no máximo " + propriedades.distanciaMaximaDias() + " dias de hoje");
        }
        return avaliarDoClube(contexto.clubeAtual(), referencia);
    }

    /**
     * Uso interno (monitor de fadiga), sem verificação de perfil: quem chama já está no contexto do
     * clube, numa transação.
     */
    @Transactional(readOnly = true)
    public Avaliacoes avaliarDoClube(UUID clubeId, LocalDate referencia) {
        ConfiguracaoDeFadiga config = vigente(clubeId);
        int alcance = config.ativas().stream()
                .mapToInt(RegraDeFadiga::alcanceDias)
                .max()
                .orElse(1);
        var periodo = historico.doPeriodo(clubeId, referencia.minusDays(alcance - 1L), referencia);
        List<FadigaDoAtleta> atletas = periodo.atletas().stream()
                .map(a -> new FadigaDoAtleta(
                        a.atleta().id(),
                        MotorDeFadiga.avaliar(
                                config.regras(),
                                new HistoricoDoAtleta(
                                        referencia,
                                        a.jogos().stream()
                                                .map(j -> new HistoricoDoAtleta.Jogo(j.data(), j.minutos()))
                                                .toList(),
                                        a.sessoes().stream()
                                                .map(s -> new HistoricoDoAtleta.Treino(s.data(), s.carga()))
                                                .toList(),
                                        periodo.partidasSemEscalacao(),
                                        periodo.diasComCarga()))))
                .toList();
        return new Avaliacoes(referencia, config.sugerida(), atletas);
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'PREPARACAO_FISICA', 'COMISSAO_TECNICA')")
    @Transactional(readOnly = true)
    public Regras regras() {
        return regras(vigente(contexto.clubeAtual()));
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'PREPARACAO_FISICA')")
    @Transactional
    public Regras salvar(UUID usuarioId, List<RegraDeFadiga> regras) {
        UUID clubeId = contexto.clubeAtual();
        var config = new ConfiguracaoDeFadiga(regras, false, Instant.now(relogio), usuarioId);
        configuracoes.salvar(clubeId, config);
        eventos.publicar(new RegrasDeFadigaAlteradas(clubeId));
        return regras(config);
    }

    private Regras regras(ConfiguracaoDeFadiga config) {
        String nome = config.atualizadaPor() == null
                ? null
                : usuarios.nomes(List.of(config.atualizadaPor())).getOrDefault(config.atualizadaPor(), "—");
        return new Regras(config, nome, propriedades.regrasSugeridas());
    }

    private ConfiguracaoDeFadiga vigente(UUID clubeId) {
        return configuracoes
                .doClube(clubeId)
                .orElseGet(() -> ConfiguracaoDeFadiga.sugerida(propriedades.regrasSugeridas()));
    }
}
