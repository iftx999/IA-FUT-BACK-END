package br.com.gestaofutebol.calendario.aplicacao;

import br.com.gestaofutebol.calendario.dominio.Chaveamento;
import br.com.gestaofutebol.calendario.dominio.Classificacao;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Jogo;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Linha;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Mando;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.CriterioDeDesempate;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.calendario.dominio.RegrasDaClassificacao;
import br.com.gestaofutebol.calendario.dominio.RegrasDeClassificacao;
import br.com.gestaofutebol.calendario.dominio.Rodada;
import br.com.gestaofutebol.calendario.dominio.Rodadas;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.calendario.dominio.ZonaDaTabela;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tabela do campeonato calculada das partidas encerradas gravadas pelo clube (fase 1). Na fase 2 ela
 * passa a ser comparada com a fonte oficial.
 */
@Service
public class ClassificacaoServico {

    public record LinhaComTime(Linha linha, Time time) {}

    public record Tabela(
            Competicao competicao,
            List<LinhaComTime> linhas,
            RegrasDaClassificacao regras,
            UUID timeDoClube,
            Optional<UUID> proximoAdversario,
            Optional<UUID> proximaPartida,
            List<Integer> rodadas,
            Mando mando,
            Optional<Integer> ateRodada) {}

    public record Chaves(
            Competicao competicao, List<Chaveamento.Fase> fases, Map<UUID, Time> times, UUID timeDoClube) {}

    public record Desempenho(
            Competicao competicao, Time time, Optional<Linha> linha, List<PartidaDetalhada> partidas) {}

    private final Competicoes competicoes;
    private final Partidas partidas;
    private final Rodadas rodadas;
    private final Times times;
    private final Clubes clubes;
    private final RegrasDeClassificacao regras;
    private final ContextoDeClube contexto;
    private final Classificacao classificacao;
    private final List<CriterioDeDesempate> criteriosPadrao;

    public ClassificacaoServico(
            Competicoes competicoes,
            Partidas partidas,
            Rodadas rodadas,
            Times times,
            Clubes clubes,
            RegrasDeClassificacao regras,
            ContextoDeClube contexto,
            @Value("${gf.classificacao.pontos-por-vitoria}") int pontosPorVitoria,
            @Value("${gf.classificacao.pontos-por-empate}") int pontosPorEmpate,
            @Value("${gf.classificacao.criterios-padrao}") List<CriterioDeDesempate> criteriosPadrao) {
        this.competicoes = competicoes;
        this.partidas = partidas;
        this.rodadas = rodadas;
        this.times = times;
        this.clubes = clubes;
        this.regras = regras;
        this.contexto = contexto;
        this.classificacao = new Classificacao(new Classificacao.Pontuacao(pontosPorVitoria, pontosPorEmpate));
        this.criteriosPadrao = List.copyOf(criteriosPadrao);
    }

    @Transactional(readOnly = true)
    public Tabela tabela(UUID competicaoId, Mando mando, Optional<Integer> ateRodada) {
        UUID clubeId = contexto.clubeAtual();
        Competicao competicao = competicao(clubeId, competicaoId);
        if (competicao.tipo() != TipoCompeticao.PONTOS_CORRIDOS) {
            throw new IllegalArgumentException("competição de mata-mata não tem tabela: veja as chaves");
        }
        UUID timeDoClube = timeDoClube(clubeId);
        List<Partida> todas = partidas.daCompeticao(clubeId, competicaoId);
        Map<UUID, Integer> numeroDaRodada = rodadas.todasDaCompeticao(clubeId, competicaoId).stream()
                .collect(Collectors.toMap(Rodada::id, Rodada::numero));
        RegrasDaClassificacao vigentes = regrasVigentes(clubeId, competicaoId);
        Map<UUID, Time> timesPorId = timesDe(todas);
        List<Linha> linhas = calcular(todas, numeroDaRodada, timesPorId, mando, ateRodada, vigentes.criterios());
        List<Integer> comJogos = todas.stream()
                .filter(p -> p.situacao() == SituacaoPartida.ENCERRADA)
                .map(p -> numeroDaRodada.get(p.rodadaId()))
                .distinct()
                .sorted()
                .toList();
        return new Tabela(
                competicao,
                linhas.stream()
                        .map(l -> new LinhaComTime(l, timesPorId.get(l.timeId())))
                        .toList(),
                vigentes,
                timeDoClube,
                proximoConfronto(todas, timeDoClube)
                        .map(p -> p.mandanteId().equals(timeDoClube) ? p.visitanteId() : p.mandanteId()),
                proximoConfronto(todas, timeDoClube).map(Partida::id),
                comJogos,
                mando,
                ateRodada);
    }

    @Transactional(readOnly = true)
    public Chaves chaves(UUID competicaoId) {
        UUID clubeId = contexto.clubeAtual();
        Competicao competicao = competicao(clubeId, competicaoId);
        if (competicao.tipo() != TipoCompeticao.MATA_MATA) {
            throw new IllegalArgumentException("competição de pontos corridos não tem chaves: veja a tabela");
        }
        List<Partida> todas = partidas.daCompeticao(clubeId, competicaoId);
        return new Chaves(
                competicao,
                Chaveamento.montar(rodadas.todasDaCompeticao(clubeId, competicaoId), todas),
                timesDe(todas),
                timeDoClube(clubeId));
    }

    /** Ficha do time na competição (por enquanto, o lugar da futura tela do confronto). */
    @Transactional(readOnly = true)
    public Desempenho desempenho(UUID competicaoId, UUID timeId) {
        UUID clubeId = contexto.clubeAtual();
        Competicao competicao = competicao(clubeId, competicaoId);
        Time time = times.porId(timeId).orElseThrow(() -> new RecursoNaoEncontradoException("Time não encontrado."));
        List<Partida> todas = partidas.daCompeticao(clubeId, competicaoId);
        List<Rodada> listaDeRodadas = rodadas.todasDaCompeticao(clubeId, competicaoId);
        Map<UUID, Rodada> rodadaPorId =
                listaDeRodadas.stream().collect(Collectors.toMap(Rodada::id, Function.identity()));
        Map<UUID, Time> timesPorId = timesDe(todas);
        Optional<Linha> linha = Optional.empty();
        if (competicao.tipo() == TipoCompeticao.PONTOS_CORRIDOS) {
            Map<UUID, Integer> numeros = listaDeRodadas.stream().collect(Collectors.toMap(Rodada::id, Rodada::numero));
            linha = calcular(
                            todas,
                            numeros,
                            timesPorId,
                            Mando.GERAL,
                            Optional.empty(),
                            regrasVigentes(clubeId, competicaoId).criterios())
                    .stream()
                    .filter(l -> l.timeId().equals(timeId))
                    .findFirst();
        }
        List<PartidaDetalhada> doTime = todas.stream()
                .filter(p -> p.envolve(timeId))
                .map(p -> new PartidaDetalhada(
                        p,
                        competicao,
                        rodadaPorId.get(p.rodadaId()),
                        timesPorId.get(p.mandanteId()),
                        timesPorId.get(p.visitanteId())))
                .toList();
        return new Desempenho(competicao, time, linha, doTime);
    }

    @Transactional(readOnly = true)
    public RegrasDaClassificacao regras(UUID competicaoId) {
        UUID clubeId = contexto.clubeAtual();
        competicao(clubeId, competicaoId);
        return regrasVigentes(clubeId, competicaoId);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    public RegrasDaClassificacao salvarRegras(
            UUID competicaoId, List<CriterioDeDesempate> criterios, List<ZonaDaTabela> zonas) {
        UUID clubeId = contexto.clubeAtual();
        competicao(clubeId, competicaoId);
        return regras.salvar(new RegrasDaClassificacao(clubeId, competicaoId, criterios, zonas));
    }

    /** Ordem padrão de desempate (configuração), mostrada como sugestão na edição. */
    public List<CriterioDeDesempate> criteriosPadrao() {
        return criteriosPadrao;
    }

    public List<CriterioDeDesempate> criteriosDisponiveis() {
        return Arrays.asList(CriterioDeDesempate.values());
    }

    private List<Linha> calcular(
            List<Partida> todas,
            Map<UUID, Integer> numeroDaRodada,
            Map<UUID, Time> timesPorId,
            Mando mando,
            Optional<Integer> ateRodada,
            List<CriterioDeDesempate> criterios) {
        List<Jogo> jogos = todas.stream()
                .filter(p -> p.situacao() == SituacaoPartida.ENCERRADA)
                .map(p -> new Jogo(
                        p.id(),
                        numeroDaRodada.get(p.rodadaId()),
                        p.dataHora(),
                        p.mandanteId(),
                        p.visitanteId(),
                        p.placar().golsMandante(),
                        p.placar().golsVisitante()))
                .toList();
        Map<UUID, String> nomes = timesPorId.values().stream().collect(Collectors.toMap(Time::id, Time::nome));
        return classificacao.calcular(timesPorId.keySet(), jogos, mando, ateRodada, criterios, nomes);
    }

    private static Optional<Partida> proximoConfronto(List<Partida> todas, UUID timeDoClube) {
        return todas.stream()
                .filter(p -> p.envolve(timeDoClube))
                .filter(p -> p.situacao() == SituacaoPartida.AGENDADA || p.situacao() == SituacaoPartida.EM_ANDAMENTO)
                .findFirst();
    }

    private Map<UUID, Time> timesDe(List<Partida> todas) {
        Set<UUID> ids = new LinkedHashSet<>();
        todas.forEach(p -> {
            ids.add(p.mandanteId());
            ids.add(p.visitanteId());
        });
        return times.porIds(new HashSet<>(ids)).stream().collect(Collectors.toMap(Time::id, Function.identity()));
    }

    private RegrasDaClassificacao regrasVigentes(UUID clubeId, UUID competicaoId) {
        return regras.daCompeticao(clubeId, competicaoId)
                .orElseGet(() -> RegrasDaClassificacao.padrao(clubeId, competicaoId, criteriosPadrao));
    }

    private Competicao competicao(UUID clubeId, UUID competicaoId) {
        return competicoes
                .porId(clubeId, competicaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Competição não encontrada."));
    }

    private UUID timeDoClube(UUID clubeId) {
        return clubes.porId(clubeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Clube não encontrado."))
                .timeId();
    }
}
