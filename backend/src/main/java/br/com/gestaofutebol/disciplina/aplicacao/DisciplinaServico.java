package br.com.gestaofutebol.disciplina.aplicacao;

import br.com.gestaofutebol.calendario.aplicacao.PartidaDetalhada;
import br.com.gestaofutebol.calendario.aplicacao.PartidaServico;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.calendario.dominio.Rodada;
import br.com.gestaofutebol.calendario.dominio.Rodadas;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.disciplina.dominio.CalculadoraDisciplinar;
import br.com.gestaofutebol.disciplina.dominio.Cartao;
import br.com.gestaofutebol.disciplina.dominio.Cartoes;
import br.com.gestaofutebol.disciplina.dominio.CartoesNaPartida;
import br.com.gestaofutebol.disciplina.dominio.EstadoDisciplinar;
import br.com.gestaofutebol.disciplina.dominio.JogoDoClube;
import br.com.gestaofutebol.disciplina.dominio.SituacaoDisciplinar;
import br.com.gestaofutebol.disciplina.dominio.SituacaoDisciplinarAlterada;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.elenco.dominio.CondicaoDisciplinar;
import br.com.gestaofutebol.elenco.dominio.ConsultaDisciplinar;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cartões e situação disciplinar do elenco. O cálculo é sempre derivado dos cartões, dos jogos e do
 * regulamento da competição: mudar o regulamento ou lançar um resultado muda a situação na hora.
 */
@Service
public class DisciplinaServico implements ConsultaDisciplinar {

    private static final Comparator<SituacaoNaCompeticao> ORDEM_DO_RESUMO = Comparator.comparing(
                    (SituacaoNaCompeticao s) -> s.situacao().estado(), Comparator.reverseOrder())
            .thenComparing(s -> s.situacao().amarelosAcumulados(), Comparator.reverseOrder())
            .thenComparing(s -> s.atleta().nome());

    private final Cartoes cartoes;
    private final Partidas partidas;
    private final Rodadas rodadas;
    private final Competicoes competicoes;
    private final Clubes clubes;
    private final Atletas atletas;
    private final PartidaServico partidaServico;
    private final ContextoDeClube contexto;
    private final Calendario calendario;
    private final Clock relogio;
    private final PublicadorDeEventos eventos;
    private final CalculadoraDisciplinar calculadora = new CalculadoraDisciplinar();

    public DisciplinaServico(
            Cartoes cartoes,
            Partidas partidas,
            Rodadas rodadas,
            Competicoes competicoes,
            Clubes clubes,
            Atletas atletas,
            PartidaServico partidaServico,
            ContextoDeClube contexto,
            Calendario calendario,
            Clock relogio,
            PublicadorDeEventos eventos) {
        this.cartoes = cartoes;
        this.partidas = partidas;
        this.rodadas = rodadas;
        this.competicoes = competicoes;
        this.clubes = clubes;
        this.atletas = atletas;
        this.partidaServico = partidaServico;
        this.contexto = contexto;
        this.calendario = calendario;
        this.relogio = relogio;
        this.eventos = eventos;
    }

    /** Cartões dos atletas do clube numa partida. */
    @Transactional(readOnly = true)
    public List<CartaoDetalhado> daPartida(UUID partidaId) {
        UUID clubeId = contexto.clubeAtual();
        carregarPartida(clubeId, partidaId);
        return detalhar(clubeId, cartoes.daPartida(clubeId, partidaId));
    }

    /** Histórico de cartões do atleta, do mais recente para o mais antigo. */
    @Transactional(readOnly = true)
    public List<CartaoDetalhado> doAtleta(UUID atletaId) {
        UUID clubeId = contexto.clubeAtual();
        atletas.porId(clubeId, atletaId).orElseThrow(() -> new RecursoNaoEncontradoException("Atleta não encontrado."));
        return detalhar(clubeId, cartoes.doAtleta(clubeId, atletaId));
    }

    /**
     * Lança um cartão. A partida precisa ser do time do clube e estar em andamento ou encerrada; o
     * atleta, ativo e do clube. Não aceita cartão depois da expulsão nem terceiro amarelo.
     */
    @Transactional
    public CartaoDetalhado lancar(UUID partidaId, UUID atletaId, TipoCartao tipo, Integer minuto) {
        UUID clubeId = contexto.clubeAtual();
        Partida partida = carregarPartida(clubeId, partidaId);
        if (partida.situacao() != SituacaoPartida.EM_ANDAMENTO && partida.situacao() != SituacaoPartida.ENCERRADA) {
            throw new IllegalArgumentException("cartão só pode ser lançado em partida em andamento ou encerrada");
        }
        if (!partida.envolve(timeDoClube(clubeId))) {
            throw new IllegalArgumentException("a partida não é do time do clube");
        }
        Atleta atleta = atletas.porId(clubeId, atletaId)
                .filter(Atleta::ativo)
                .orElseThrow(() -> new IllegalArgumentException("atleta não encontrado no elenco ativo"));
        List<Cartao> doAtletaNaPartida = cartoes.daPartida(clubeId, partidaId).stream()
                .filter(c -> c.atletaId().equals(atletaId))
                .toList();
        new CartoesNaPartida(doAtletaNaPartida).exigirQueAceita(tipo);
        Competicao competicao = competicoes
                .porId(clubeId, partida.competicaoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Competição não encontrada."));
        SituacaoDisciplinar antes = situacaoDe(clubeId, competicao, atleta.id());
        Cartao novo = cartoes.salvar(new Cartao(
                UUID.randomUUID(),
                clubeId,
                partida.id(),
                partida.competicaoId(),
                atleta.id(),
                tipo,
                minuto,
                Instant.now(relogio)));
        SituacaoDisciplinar depois = situacaoDe(clubeId, competicao, atleta.id());
        if (depois.estado() != antes.estado() && depois.estado() != EstadoDisciplinar.REGULAR) {
            eventos.publicar(new SituacaoDisciplinarAlterada(
                    clubeId,
                    atleta.id(),
                    competicao.id(),
                    antes.estado(),
                    depois.estado(),
                    depois.jogosDeSuspensao(),
                    novo.id()));
        }
        return detalhar(clubeId, List.of(novo)).getFirst();
    }

    /**
     * O cartão seria aceito por {@link #lancar}? Para a importação recusar sem exceção (uma exceção
     * marcaria a transação inteira para desfazer).
     */
    @Transactional(readOnly = true)
    public boolean aceitaCartao(UUID partidaId, UUID atletaId, TipoCartao tipo) {
        UUID clubeId = contexto.clubeAtual();
        Optional<Partida> partida = partidas.porId(clubeId, partidaId);
        if (partida.isEmpty()
                || (partida.get().situacao() != SituacaoPartida.EM_ANDAMENTO
                        && partida.get().situacao() != SituacaoPartida.ENCERRADA)
                || !partida.get().envolve(timeDoClube(clubeId))
                || atletas.porId(clubeId, atletaId).filter(Atleta::ativo).isEmpty()) {
            return false;
        }
        List<Cartao> doAtletaNaPartida = cartoes.daPartida(clubeId, partidaId).stream()
                .filter(c -> c.atletaId().equals(atletaId))
                .toList();
        try {
            new CartoesNaPartida(doAtletaNaPartida).exigirQueAceita(tipo);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Remove um cartão lançado por engano. */
    @Transactional
    public void remover(UUID cartaoId) {
        UUID clubeId = contexto.clubeAtual();
        Cartao cartao = cartoes.porId(clubeId, cartaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cartão não encontrado."));
        cartoes.remover(cartao);
    }

    /**
     * Situação de quem tem cartão na competição informada ou, sem competição, nas competições em
     * disputa: suspensos primeiro, depois pendurados, depois por amarelos acumulados.
     */
    @Transactional(readOnly = true)
    public Pagina<SituacaoNaCompeticao> resumo(Optional<UUID> competicaoId, PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        List<Competicao> alvo = competicaoId
                .map(id -> List.of(competicoes
                        .porId(clubeId, id)
                        .orElseThrow(() -> new RecursoNaoEncontradoException("Competição não encontrada."))))
                .orElseGet(() -> emDisputa(clubeId));
        List<SituacaoNaCompeticao> todas = calcular(clubeId, alvo, Optional.empty());
        todas.sort(ORDEM_DO_RESUMO);
        return Pagina.de(todas, pedido);
    }

    /**
     * Condição que entra no status do atleta: SUSPENSO se suspenso em alguma competição em disputa,
     * PENDURADO se pendurado em alguma.
     */
    @Override
    @Transactional(readOnly = true)
    public Map<UUID, CondicaoDisciplinar> condicoes(UUID clubeId, Collection<UUID> atletaIds) {
        if (atletaIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, CondicaoDisciplinar> resultado = new LinkedHashMap<>();
        for (SituacaoNaCompeticao s : calcular(clubeId, emDisputa(clubeId), Optional.of(Set.copyOf(atletaIds)))) {
            CondicaoDisciplinar condicao = switch (s.situacao().estado()) {
                case SUSPENSO -> CondicaoDisciplinar.SUSPENSO;
                case PENDURADO -> CondicaoDisciplinar.PENDURADO;
                case REGULAR -> CondicaoDisciplinar.REGULAR;
            };
            resultado.merge(s.atleta().id(), condicao, (a, b) -> a.compareTo(b) >= 0 ? a : b);
        }
        return resultado;
    }

    /**
     * Competições que contam para o status: as da temporada atual em diante. Suspensão de temporada
     * passada não tira o atleta do jogo (decisão registrada em docs/08-regras-disciplinares.md).
     */
    private List<Competicao> emDisputa(UUID clubeId) {
        int ano = calendario.hoje().getYear();
        return competicoes.doClube(clubeId).stream()
                .filter(c -> c.temporada() >= ano)
                .toList();
    }

    /** Uma consulta por tipo de dado (competições, partidas, rodadas, cartões, atletas): sem N+1. */
    private List<SituacaoNaCompeticao> calcular(
            UUID clubeId, List<Competicao> alvo, Optional<Set<UUID>> somenteAtletas) {
        if (alvo.isEmpty()) {
            return new ArrayList<>();
        }
        Map<UUID, Competicao> competicoesPorId = indexar(alvo, Competicao::id);
        List<Cartao> todos = cartoes.dasCompeticoes(clubeId, competicoesPorId.keySet()).stream()
                .filter(c -> somenteAtletas.map(s -> s.contains(c.atletaId())).orElse(true))
                .toList();
        if (todos.isEmpty()) {
            return new ArrayList<>();
        }
        List<Partida> jogos = partidas.doTime(clubeId, timeDoClube(clubeId), competicoesPorId.keySet());
        Map<UUID, Integer> numeroDaRodada =
                rodadas.porIds(clubeId, jogos.stream().map(Partida::rodadaId).collect(Collectors.toSet())).stream()
                        .collect(Collectors.toMap(Rodada::id, Rodada::numero));
        Map<UUID, List<JogoDoClube>> jogosPorCompeticao = jogos.stream()
                .collect(Collectors.groupingBy(
                        Partida::competicaoId,
                        Collectors.mapping(
                                p -> new JogoDoClube(
                                        p.id(),
                                        numeroDaRodada.getOrDefault(p.rodadaId(), 1),
                                        p.situacao() == SituacaoPartida.ENCERRADA),
                                Collectors.toList())));
        Map<UUID, Atleta> atletasPorId = indexar(
                atletas.porIds(clubeId, todos.stream().map(Cartao::atletaId).collect(Collectors.toSet())), Atleta::id);

        List<SituacaoNaCompeticao> resultado = new ArrayList<>();
        Map<UUID, Map<UUID, List<Cartao>>> porCompeticaoEAtleta = todos.stream()
                .collect(Collectors.groupingBy(Cartao::competicaoId, Collectors.groupingBy(Cartao::atletaId)));
        porCompeticaoEAtleta.forEach((competicaoId, porAtleta) -> {
            Competicao competicao = competicoesPorId.get(competicaoId);
            List<JogoDoClube> jogosDaCompeticao = jogosPorCompeticao.getOrDefault(competicaoId, List.of());
            porAtleta.forEach((atletaId, doAtleta) -> {
                Atleta atleta = atletasPorId.get(atletaId);
                if (atleta == null) {
                    return;
                }
                SituacaoDisciplinar situacao =
                        calculadora.calcular(competicao.regulamento(), jogosDaCompeticao, doAtleta);
                int amarelos = (int) doAtleta.stream().filter(Cartao::amarelo).count();
                resultado.add(
                        new SituacaoNaCompeticao(atleta, competicao, situacao, amarelos, doAtleta.size() - amarelos));
            });
        });
        return resultado;
    }

    private List<CartaoDetalhado> detalhar(UUID clubeId, List<Cartao> lista) {
        if (lista.isEmpty()) {
            return List.of();
        }
        Set<UUID> partidaIds = new HashSet<>();
        Set<UUID> atletaIds = new HashSet<>();
        lista.forEach(c -> {
            partidaIds.add(c.partidaId());
            atletaIds.add(c.atletaId());
        });
        Map<UUID, PartidaDetalhada> partidasPorId =
                indexar(partidaServico.porIds(partidaIds), d -> d.partida().id());
        Map<UUID, Atleta> atletasPorId = indexar(atletas.porIds(clubeId, atletaIds), Atleta::id);
        return lista.stream()
                .map(c -> new CartaoDetalhado(c, atletasPorId.get(c.atletaId()), partidasPorId.get(c.partidaId())))
                .toList();
    }

    private Partida carregarPartida(UUID clubeId, UUID partidaId) {
        return partidas.porId(clubeId, partidaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Partida não encontrada."));
    }

    private SituacaoDisciplinar situacaoDe(UUID clubeId, Competicao competicao, UUID atletaId) {
        return calcular(clubeId, List.of(competicao), Optional.of(Set.of(atletaId))).stream()
                .map(SituacaoNaCompeticao::situacao)
                .findFirst()
                .orElse(SituacaoDisciplinar.REGULAR);
    }

    private UUID timeDoClube(UUID clubeId) {
        return clubes.porId(clubeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Clube não encontrado."))
                .timeId();
    }

    private static <T> Map<UUID, T> indexar(List<T> itens, Function<T, UUID> chave) {
        return itens.stream().collect(Collectors.toMap(chave, Function.identity(), (a, b) -> a));
    }
}
