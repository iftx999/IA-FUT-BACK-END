package br.com.gestaofutebol.calendario.aplicacao;

import br.com.gestaofutebol.calendario.dominio.CalendarioDaTabela;
import br.com.gestaofutebol.calendario.dominio.CenarioDaTabela;
import br.com.gestaofutebol.calendario.dominio.Classificacao;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Jogo;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Linha;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Mando;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.calendario.dominio.Rodada;
import br.com.gestaofutebol.calendario.dominio.Rodadas;
import br.com.gestaofutebol.calendario.dominio.SimulacaoDaTabela;
import br.com.gestaofutebol.calendario.dominio.SimulacaoDaTabela.JogoRestante;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.calendario.dominio.TextoDoCenario;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cenário do clube na tabela (T033), calculado na hora das partidas gravadas. Nada é guardado. */
@Service
public class CenarioServico {

    /** Por que não há cálculo. */
    public enum Motivo {
        CLUBE_SEM_JOGOS,
        CALENDARIO_INCOMPLETO
    }

    public record ProximoJogo(UUID partidaId, Time adversario, boolean mandante, Instant dataHora, boolean adiado) {}

    /** O que foi calculado, com as frases que o LLM pode explicar. */
    public record Calculado(
            Time time,
            int posicao,
            int pontos,
            int pontosMaximos,
            int jogosRestantes,
            List<ProximoJogo> proximos,
            CenarioDaTabela cenario,
            List<TextoDoCenario.Item> itens) {}

    /** {@code calculado} é vazio quando há {@code motivo}. */
    public record Cenario(
            UUID competicaoId,
            String competicao,
            CalendarioDaTabela calendario,
            Optional<Motivo> motivo,
            Optional<Calculado> calculado) {}

    private static final int PROXIMOS = 2;

    private final ClassificacaoServico classificacao;
    private final Partidas partidas;
    private final Rodadas rodadas;
    private final ContextoDeClube contexto;
    private final Classificacao.Pontuacao pontuacao;
    private final int maximoDePassos;

    public CenarioServico(
            ClassificacaoServico classificacao,
            Partidas partidas,
            Rodadas rodadas,
            ContextoDeClube contexto,
            @Value("${gf.classificacao.pontos-por-vitoria}") int pontosPorVitoria,
            @Value("${gf.classificacao.pontos-por-empate}") int pontosPorEmpate,
            @Value("${gf.classificacao.cenario.maximo-de-passos}") int maximoDePassos) {
        this.classificacao = classificacao;
        this.partidas = partidas;
        this.rodadas = rodadas;
        this.contexto = contexto;
        this.pontuacao = new Classificacao.Pontuacao(pontosPorVitoria, pontosPorEmpate);
        this.maximoDePassos = maximoDePassos;
    }

    /** @param calendarioConferido o usuário afirma que não falta jogo, mesmo fora do formato de turnos */
    @Transactional(readOnly = true)
    public Cenario cenario(UUID competicaoId, boolean calendarioConferido) {
        UUID clubeId = contexto.clubeAtual();
        ClassificacaoServico.Tabela tabela = classificacao.tabela(competicaoId, Mando.GERAL, Optional.empty());
        List<Partida> todas = partidas.daCompeticao(clubeId, competicaoId);
        CalendarioDaTabela calendario = CalendarioDaTabela.de(todas);
        UUID clube = tabela.timeDoClube();
        Optional<Motivo> motivo = todas.stream().noneMatch(p -> p.envolve(clube))
                ? Optional.of(Motivo.CLUBE_SEM_JOGOS)
                : calendario.completo() || calendarioConferido
                        ? Optional.empty()
                        : Optional.of(Motivo.CALENDARIO_INCOMPLETO);
        return new Cenario(
                competicaoId,
                tabela.competicao().nome(),
                calendario,
                motivo,
                motivo.isPresent()
                        ? Optional.empty()
                        : Optional.of(calcular(clubeId, tabela, todas, calendario.completo())));
    }

    private Calculado calcular(
            UUID clubeId, ClassificacaoServico.Tabela tabela, List<Partida> todas, boolean calendarioCompleto) {
        UUID clube = tabela.timeDoClube();
        Map<UUID, Integer> numeroDaRodada = rodadas
                .todasDaCompeticao(clubeId, tabela.competicao().id())
                .stream()
                .collect(Collectors.toMap(Rodada::id, Rodada::numero));
        Map<UUID, Time> times = tabela.linhas().stream()
                .collect(Collectors.toMap(l -> l.time().id(), ClassificacaoServico.LinhaComTime::time));
        List<Jogo> encerrados = new ArrayList<>();
        List<Partida> pendentes = new ArrayList<>();
        for (Partida p : todas) {
            if (p.situacao() == SituacaoPartida.ENCERRADA) {
                encerrados.add(new Jogo(
                        p.id(),
                        numeroDaRodada.get(p.rodadaId()),
                        p.dataHora(),
                        p.mandanteId(),
                        p.visitanteId(),
                        p.placar().golsMandante(),
                        p.placar().golsVisitante()));
            } else {
                pendentes.add(p);
            }
        }
        // Jogo adiado está sem data nova: vai para o fim da fila de próximos.
        pendentes.sort(Comparator.comparing((Partida p) -> p.situacao() == SituacaoPartida.ADIADA)
                .thenComparing(Partida::dataHora)
                .thenComparing(Partida::id));
        SimulacaoDaTabela simulacao = new SimulacaoDaTabela(
                clube,
                times.keySet().stream().sorted().toList(),
                encerrados,
                pendentes.stream()
                        .map(p -> new JogoRestante(
                                p.id(),
                                numeroDaRodada.get(p.rodadaId()),
                                p.dataHora(),
                                p.mandanteId(),
                                p.visitanteId()))
                        .toList(),
                pontuacao,
                tabela.regras().criterios(),
                maximoDePassos);
        CenarioDaTabela cenario =
                CenarioDaTabela.montar(simulacao, tabela.regras().zonas(), times.size(), pontuacao);
        Linha linha = tabela.linhas().stream()
                .map(ClassificacaoServico.LinhaComTime::linha)
                .filter(l -> l.timeId().equals(clube))
                .findFirst()
                .orElseThrow();
        List<ProximoJogo> proximos = pendentes.stream()
                .filter(p -> p.envolve(clube))
                .limit(PROXIMOS)
                .map(p -> {
                    boolean mandante = p.mandanteId().equals(clube);
                    return new ProximoJogo(
                            p.id(),
                            times.get(mandante ? p.visitanteId() : p.mandanteId()),
                            mandante,
                            p.dataHora(),
                            p.situacao() == SituacaoPartida.ADIADA);
                })
                .toList();
        int restantes = simulacao.restantesDoClube().size();
        return new Calculado(
                times.get(clube),
                linha.posicao(),
                linha.pontos(),
                simulacao.pontosMaximos(),
                restantes,
                proximos,
                cenario,
                TextoDoCenario.itens(
                        new TextoDoCenario.Situando(
                                times.get(clube).nome(),
                                linha.posicao(),
                                linha.pontos(),
                                restantes,
                                simulacao.pontosMaximos(),
                                proximos.stream()
                                        .map(p -> p.adversario().nome())
                                        .toList()),
                        cenario,
                        calendarioCompleto));
    }
}
