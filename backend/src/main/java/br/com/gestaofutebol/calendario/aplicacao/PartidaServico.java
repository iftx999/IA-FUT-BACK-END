package br.com.gestaofutebol.calendario.aplicacao;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.FiltroDePartidas;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.Rodada;
import br.com.gestaofutebol.calendario.dominio.Rodadas;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Partidas e calendário do clube do contexto. */
@Service
public class PartidaServico {

    private final Partidas partidas;
    private final Rodadas rodadas;
    private final Competicoes competicoes;
    private final Times times;
    private final Clubes clubes;
    private final ContextoDeClube contexto;
    private final PublicadorDeEventos eventos;
    private final Clock relogio;

    public PartidaServico(
            Partidas partidas,
            Rodadas rodadas,
            Competicoes competicoes,
            Times times,
            Clubes clubes,
            ContextoDeClube contexto,
            PublicadorDeEventos eventos,
            Clock relogio) {
        this.partidas = partidas;
        this.rodadas = rodadas;
        this.competicoes = competicoes;
        this.times = times;
        this.clubes = clubes;
        this.contexto = contexto;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /**
     * Calendário. Com {@code apenasDoClube}, só os jogos do time do clube; sem, todos os jogos
     * lançados (inclusive entre outros times da competição).
     */
    @Transactional(readOnly = true)
    public Pagina<PartidaDetalhada> listar(
            Optional<UUID> competicaoId, FiltroDePartidas.Periodo periodo, boolean apenasDoClube, PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        Optional<UUID> timeDoClube =
                apenasDoClube ? Optional.of(clubeAtual(clubeId).timeId()) : Optional.empty();
        Pagina<Partida> pagina =
                partidas.buscar(clubeId, new FiltroDePartidas(competicaoId, timeDoClube, periodo), pedido);
        List<PartidaDetalhada> detalhadas = detalhar(clubeId, pagina.itens());
        return new Pagina<>(detalhadas, pagina.pagina(), pagina.tamanho(), pagina.total());
    }

    @Transactional(readOnly = true)
    public PartidaDetalhada porId(UUID id) {
        UUID clubeId = contexto.clubeAtual();
        return detalhar(clubeId, List.of(carregar(clubeId, id))).getFirst();
    }

    /** Partidas detalhadas, para outros módulos (ex.: histórico de cartões). Ignora ids inexistentes. */
    @Transactional(readOnly = true)
    public List<PartidaDetalhada> porIds(java.util.Collection<UUID> ids) {
        UUID clubeId = contexto.clubeAtual();
        return detalhar(clubeId, partidas.porIds(clubeId, ids));
    }

    /**
     * Partida já lançada na competição com o mesmo mandante e visitante (para a importação não duplicar
     * o que o clube lançou à mão). Havendo mais de uma, vale a da mesma rodada.
     */
    @Transactional(readOnly = true)
    public Optional<Partida> doConfronto(UUID competicaoId, int rodada, UUID mandanteId, UUID visitanteId) {
        UUID clubeId = contexto.clubeAtual();
        List<Partida> confronto = partidas.daCompeticao(clubeId, competicaoId).stream()
                .filter(p ->
                        p.mandanteId().equals(mandanteId) && p.visitanteId().equals(visitanteId))
                .toList();
        if (confronto.size() <= 1) {
            return confronto.stream().findFirst();
        }
        Optional<UUID> daRodada =
                rodadas.daCompeticao(clubeId, competicaoId, rodada).map(Rodada::id);
        return confronto.stream()
                .filter(p -> daRodada.isPresent() && p.rodadaId().equals(daRodada.get()))
                .findFirst();
    }

    /** Número da rodada da partida. */
    @Transactional(readOnly = true)
    public int numeroDaRodada(Partida partida) {
        return rodadas.porIds(partida.clubeId(), Set.of(partida.rodadaId())).stream()
                .findFirst()
                .map(Rodada::numero)
                .orElse(0);
    }

    @Transactional
    public PartidaDetalhada lancar(DadosDaPartida dados) {
        UUID clubeId = contexto.clubeAtual();
        exigirTimes(dados);
        Rodada rodada = rodadaDe(clubeId, dados);
        Partida nova = Partida.agendada(rodada, dados.dataHora(), dados.mandanteId(), dados.visitanteId());
        return detalhar(clubeId, List.of(partidas.salvar(nova))).getFirst();
    }

    @Transactional
    public PartidaDetalhada atualizar(UUID id, DadosDaPartida dados) {
        UUID clubeId = contexto.clubeAtual();
        Partida atual = carregar(clubeId, id);
        if (!atual.competicaoId().equals(dados.competicaoId())) {
            throw new IllegalArgumentException("a competição de uma partida não muda; lance outra partida");
        }
        exigirTimes(dados);
        Rodada rodada = rodadaDe(clubeId, dados);
        Partida alterada = atual.comDados(rodada, dados.dataHora(), dados.mandanteId(), dados.visitanteId());
        return detalhar(clubeId, List.of(partidas.salvar(alterada))).getFirst();
    }

    /**
     * Registra situação e placar lançados à mão (ficam marcados como lançamento manual). O primeiro
     * encerramento publica {@code PartidaEncerrada}.
     */
    @Transactional
    public PartidaDetalhada registrarResultado(UUID id, SituacaoPartida situacao, Placar placar) {
        return registrar(id, situacao, placar, true);
    }

    /**
     * Registra situação e placar trazidos (ou confirmados) por uma fonte: tiram a marca de lançamento
     * manual. Mesmo evento único de encerramento do lançamento à mão.
     */
    @Transactional
    public PartidaDetalhada registrarResultadoImportado(UUID id, SituacaoPartida situacao, Placar placar) {
        return registrar(id, situacao, placar, false);
    }

    private PartidaDetalhada registrar(UUID id, SituacaoPartida situacao, Placar placar, boolean manual) {
        UUID clubeId = contexto.clubeAtual();
        Partida.ResultadoRegistrado resultado =
                carregar(clubeId, id).comResultado(situacao, placar, Instant.now(relogio), manual);
        Partida salva = partidas.salvar(resultado.partida());
        resultado.evento().ifPresent(eventos::publicar);
        return detalhar(clubeId, List.of(salva)).getFirst();
    }

    private Rodada rodadaDe(UUID clubeId, DadosDaPartida dados) {
        Competicao competicao = competicoes
                .porId(clubeId, dados.competicaoId())
                .orElseThrow(() -> new IllegalArgumentException("competição não encontrada"));
        Optional<Rodada> existente = rodadas.daCompeticao(clubeId, competicao.id(), dados.numeroRodada());
        if (existente.isEmpty()) {
            return rodadas.salvar(Rodada.nova(competicao, dados.numeroRodada(), dados.descricaoRodada()));
        }
        Rodada rodada = existente.get();
        boolean mudouDescricao = dados.descricaoRodada() != null
                && !dados.descricaoRodada()
                        .strip()
                        .equals(Optional.ofNullable(rodada.descricao()).orElse(""));
        return mudouDescricao ? rodadas.salvar(rodada.comDescricao(dados.descricaoRodada())) : rodada;
    }

    private void exigirTimes(DadosDaPartida dados) {
        if (dados.mandanteId().equals(dados.visitanteId())) {
            throw new IllegalArgumentException("mandante e visitante devem ser times diferentes");
        }
        Set<UUID> pedidos = Set.of(dados.mandanteId(), dados.visitanteId());
        if (times.porIds(pedidos).size() != pedidos.size()) {
            throw new IllegalArgumentException("time não encontrado");
        }
    }

    /** Carrega competições, rodadas e times de uma vez para a página toda (sem N+1). */
    private List<PartidaDetalhada> detalhar(UUID clubeId, List<Partida> lista) {
        if (lista.isEmpty()) {
            return List.of();
        }
        Map<UUID, Competicao> competicoesPorId = indexar(
                competicoes.porIds(
                        clubeId, lista.stream().map(Partida::competicaoId).collect(Collectors.toSet())),
                Competicao::id);
        Map<UUID, Rodada> rodadasPorId = indexar(
                rodadas.porIds(clubeId, lista.stream().map(Partida::rodadaId).collect(Collectors.toSet())), Rodada::id);
        Map<UUID, Time> timesPorId = indexar(
                times.porIds(lista.stream()
                        .flatMap(p -> Stream.of(p.mandanteId(), p.visitanteId()))
                        .collect(Collectors.toSet())),
                Time::id);
        return lista.stream()
                .map(p -> new PartidaDetalhada(
                        p,
                        competicoesPorId.get(p.competicaoId()),
                        rodadasPorId.get(p.rodadaId()),
                        timesPorId.get(p.mandanteId()),
                        timesPorId.get(p.visitanteId())))
                .toList();
    }

    private static <T> Map<UUID, T> indexar(List<T> itens, Function<T, UUID> chave) {
        return itens.stream().collect(Collectors.toMap(chave, Function.identity()));
    }

    private Partida carregar(UUID clubeId, UUID id) {
        return partidas.porId(clubeId, id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Partida não encontrada."));
    }

    private Clube clubeAtual(UUID clubeId) {
        return clubes.porId(clubeId).orElseThrow(() -> new RecursoNaoEncontradoException("Clube não encontrado."));
    }
}
