package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.ingestao.dominio.AcaoNaColeta;
import br.com.gestaofutebol.ingestao.dominio.AcoesNaColeta;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import br.com.gestaofutebol.ingestao.dominio.ConflitoEmRevisao;
import br.com.gestaofutebol.ingestao.dominio.ConflitosEmRevisao;
import br.com.gestaofutebol.ingestao.dominio.EstatisticasDaFonte;
import br.com.gestaofutebol.ingestao.dominio.FonteAlterada;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.JanelaDeColeta;
import br.com.gestaofutebol.ingestao.dominio.PartidaParaColeta;
import br.com.gestaofutebol.ingestao.dominio.PartidasParaColetas;
import br.com.gestaofutebol.ingestao.dominio.PlanoDeColetas;
import br.com.gestaofutebol.ingestao.dominio.SaudeDaFonte;
import br.com.gestaofutebol.ingestao.dominio.StatusDaFonte;
import br.com.gestaofutebol.ingestao.dominio.TipoDeAcao;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Painel de saúde das fontes (T019), do ANALISTA e do GESTOR: estado de cada fonte, conflitos para
 * revisar, histórico das ações e as ações em si (reexecutar coleta, pausar ou ativar fonte, resolver
 * conflito). Toda ação vai para o histórico com usuário e data.
 */
@Service
@PreAuthorize("hasAnyRole('ANALISTA', 'GESTOR')")
public class PainelDeFontes {

    /** Com falha primeiro, para o analista ver o problema sem rolar. */
    private static final Map<StatusDaFonte, Integer> ORDEM =
            Map.of(StatusDaFonte.COM_FALHA, 0, StatusDaFonte.ATIVA, 1, StatusDaFonte.DESATIVADA, 2);

    private final FontesDeDados fontes;
    private final ColetasBrutas coletas;
    private final PartidasParaColetas partidas;
    private final ConflitosEmRevisao conflitos;
    private final AcoesNaColeta acoes;
    private final RegistroDeAcoes registro;
    private final ColetaServico coletaServico;
    private final ContextoDeClube contexto;
    private final PropriedadesDaIngestao propriedades;
    private final PublicadorDeEventos eventos;
    private final Clock relogio;

    public PainelDeFontes(
            FontesDeDados fontes,
            ColetasBrutas coletas,
            PartidasParaColetas partidas,
            ConflitosEmRevisao conflitos,
            AcoesNaColeta acoes,
            RegistroDeAcoes registro,
            ColetaServico coletaServico,
            ContextoDeClube contexto,
            PropriedadesDaIngestao propriedades,
            PublicadorDeEventos eventos,
            Clock relogio) {
        this.eventos = eventos;
        this.fontes = fontes;
        this.coletas = coletas;
        this.partidas = partidas;
        this.conflitos = conflitos;
        this.acoes = acoes;
        this.registro = registro;
        this.coletaServico = coletaServico;
        this.contexto = contexto;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    /** Uma linha por fonte do clube: as com problema primeiro, depois por nome. */
    @Transactional(readOnly = true)
    public List<SaudeDaFonte> saude() {
        UUID clubeId = contexto.clubeAtual();
        Instant agora = Instant.now(relogio);
        List<FonteDados> doClube = fontes.doClube(clubeId);
        Map<UUID, EstatisticasDaFonte> numeros =
                coletas.estatisticas(clubeId, agora.minus(propriedades.painel().janelaRecente()));
        Duration horizonte = doClube.stream()
                .map(FonteDados::maiorAntecedencia)
                .max(Comparator.naturalOrder())
                .orElse(Duration.ZERO);
        // Uma consulta de partidas para todas as fontes; a próxima janela pode ser de um jogo além do
        // horizonte de coleta (o jogo daqui a 10 dias tem a janela de 48 h daqui a 8).
        // Jogos que já começaram ainda podem ter a coleta do resultado pela frente.
        List<PartidaParaColeta> proximas = doClube.isEmpty()
                ? List.of()
                : partidas.comInicioEntre(
                        clubeId,
                        agora.minus(FonteDados.APOS_O_JOGO_MAXIMO),
                        agora.plus(horizonte).plus(FonteDados.ANTECEDENCIA_MAXIMA));
        return doClube.stream()
                .map(f -> SaudeDaFonte.de(
                        f,
                        numeros.get(f.id()),
                        PlanoDeColetas.proxima(f, proximas, agora)
                                .map(JanelaDeColeta::momento)
                                .orElse(null)))
                .sorted(Comparator.comparing((SaudeDaFonte s) -> ORDEM.get(s.status()))
                        .thenComparing(s -> s.fonte().nome(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Coleta da mesma janela, agora; aparece no histórico. Fonte pausada recusa. */
    public ColetaBruta reexecutar(UUID usuarioId, UUID coletaId) {
        UUID clubeId = contexto.clubeAtual();
        ColetaBruta nova = coletaServico.reexecutar(clubeId, coletaId);
        registro.registrarReexecucao(usuarioId, nova);
        return nova;
    }

    /** Pausa ou ativa a fonte. Sem mudança, não grava nada. */
    @Transactional
    public FonteDados definirAtiva(UUID usuarioId, UUID fonteId, boolean ativa) {
        UUID clubeId = contexto.clubeAtual();
        FonteDados fonte = fontes.porId(clubeId, fonteId).orElseThrow(() -> new RecursoNaoEncontradoException("Fonte"));
        if (fonte.ativa() == ativa) {
            return fonte;
        }
        FonteDados salva = fontes.salvar(fonte.comAtiva(ativa));
        eventos.publicar(FonteAlterada.entre(fonte, salva));
        registro.registrar(
                usuarioId,
                ativa ? TipoDeAcao.ATIVAR_FONTE : TipoDeAcao.PAUSAR_FONTE,
                fonteId,
                (ativa ? "Ativou a fonte " : "Pausou a fonte ") + fonte.nome());
        return salva;
    }

    @Transactional(readOnly = true)
    public Pagina<ConflitoEmRevisao> conflitosPendentes(PedidoPagina pedido) {
        return conflitos.pendentes(contexto.clubeAtual(), pedido);
    }

    /** O analista diz qual fonte tem o valor certo. */
    @Transactional
    public ConflitoEmRevisao resolverConflito(UUID usuarioId, UUID conflitoId, String fonteCorreta) {
        UUID clubeId = contexto.clubeAtual();
        ConflitoEmRevisao conflito =
                conflitos.porId(clubeId, conflitoId).orElseThrow(() -> new RecursoNaoEncontradoException("Conflito"));
        if (conflito.situacao() != ConflitoEmRevisao.Situacao.PENDENTE) {
            throw new IllegalArgumentException("este conflito já foi resolvido");
        }
        ConflitoDeFontes.Valor escolhido = conflito.valores().stream()
                .filter(v -> v.fonte().equals(fonteCorreta))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("escolha uma das fontes do conflito"));
        String valor = escolhido.fonte() + ": " + escolhido.valor();
        conflitos.resolver(clubeId, conflitoId, valor, usuarioId, Instant.now(relogio));
        registro.registrar(
                usuarioId,
                TipoDeAcao.RESOLVER_CONFLITO,
                conflitoId,
                "Resolveu o conflito de " + conflito.dado()
                        + (conflito.partida() == null ? "" : " em " + conflito.partida()) + ": vale " + valor);
        return conflitos.porId(clubeId, conflitoId).orElseThrow();
    }

    @Transactional(readOnly = true)
    public Pagina<AcaoNaColeta> historico(PedidoPagina pedido) {
        return acoes.listar(contexto.clubeAtual(), pedido);
    }
}
