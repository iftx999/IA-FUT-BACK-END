package br.com.gestaofutebol.carga.aplicacao;

import br.com.gestaofutebol.carga.dominio.AtletaDoElenco;
import br.com.gestaofutebol.carga.dominio.CargaTreino;
import br.com.gestaofutebol.carga.dominio.CargasDeTreino;
import br.com.gestaofutebol.carga.dominio.DadosDaPartida;
import br.com.gestaofutebol.carga.dominio.ElencoParaCarga;
import br.com.gestaofutebol.carga.dominio.JogoDisputado;
import br.com.gestaofutebol.carga.dominio.Minutagem;
import br.com.gestaofutebol.carga.dominio.PartidasParaMinutos;
import br.com.gestaofutebol.carga.dominio.ResumoDeJogos;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resumo de carga e jogos por atleta num período (preparação física, gestor e comissão técnica) e o
 * detalhe de um atleta, com cada sessão e cada jogo (preparação física e gestor).
 */
@Service
public class PainelDeCargaServico {

    public record ResumoDoAtleta(
            AtletaDoElenco atleta, int sessoes, int minutosDeTreino, BigDecimal cargaTotal, ResumoDeJogos jogos) {}

    public record JogoDoAtleta(
            UUID partidaId, LocalDate data, String adversario, int minutos, boolean titular, boolean expulso) {}

    public record DetalheDoAtleta(
            ResumoDoAtleta resumo, List<CargaTreino> sessoes, List<JogoDoAtleta> jogos, LocalDate de, LocalDate ate) {}

    private final ElencoParaCarga elenco;
    private final CargasDeTreino cargas;
    private final PartidasParaMinutos partidas;
    private final CalculoDeMinutos calculo;
    private final ContextoDeClube contexto;
    private final Calendario calendario;
    private final PropriedadesDaCarga propriedades;

    public PainelDeCargaServico(
            ElencoParaCarga elenco,
            CargasDeTreino cargas,
            PartidasParaMinutos partidas,
            CalculoDeMinutos calculo,
            ContextoDeClube contexto,
            Calendario calendario,
            PropriedadesDaCarga propriedades) {
        this.elenco = elenco;
        this.cargas = cargas;
        this.partidas = partidas;
        this.calculo = calculo;
        this.contexto = contexto;
        this.calendario = calendario;
        this.propriedades = propriedades;
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'PREPARACAO_FISICA', 'COMISSAO_TECNICA')")
    @Transactional(readOnly = true)
    public List<ResumoDoAtleta> resumo(LocalDate de, LocalDate ate) {
        validarPeriodo(de, ate);
        UUID clubeId = contexto.clubeAtual();
        Map<UUID, List<CargaTreino>> porAtleta =
                cargas.doPeriodo(clubeId, null, de, ate).stream().collect(Collectors.groupingBy(CargaTreino::atletaId));
        List<Jogo> jogos = jogos(clubeId, de, ate);
        LocalDate hoje = calendario.hoje();
        return elenco.ativos(clubeId).stream()
                .map(a -> resumir(a, porAtleta.getOrDefault(a.id(), List.of()), jogos, hoje))
                .toList();
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'PREPARACAO_FISICA')")
    @Transactional(readOnly = true)
    public DetalheDoAtleta detalhe(UUID atletaId, LocalDate de, LocalDate ate) {
        validarPeriodo(de, ate);
        UUID clubeId = contexto.clubeAtual();
        AtletaDoElenco atleta = elenco.ativos(clubeId).stream()
                .filter(a -> a.id().equals(atletaId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atleta"));
        List<CargaTreino> sessoes = cargas.doPeriodo(clubeId, atletaId, de, ate);
        List<Jogo> jogos = jogos(clubeId, de, ate);
        List<JogoDoAtleta> disputados = jogos.stream()
                .flatMap(j -> j.minutagem().participacoes().stream()
                        .filter(p -> p.atletaId().equals(atletaId) && p.minutos() > 0)
                        .map(p -> new JogoDoAtleta(
                                j.dados().partidaId(),
                                j.data(),
                                j.dados().adversario(),
                                p.minutos(),
                                p.titular(),
                                p.expulso())))
                .sorted(java.util.Comparator.comparing(JogoDoAtleta::data).reversed())
                .toList();
        return new DetalheDoAtleta(resumir(atleta, sessoes, jogos, calendario.hoje()), sessoes, disputados, de, ate);
    }

    private record Jogo(DadosDaPartida dados, LocalDate data, Minutagem minutagem) {}

    private List<Jogo> jogos(UUID clubeId, LocalDate de, LocalDate ate) {
        return partidas
                .encerradasComEscalacao(
                        clubeId,
                        de.atStartOfDay(Calendario.FUSO).toInstant(),
                        ate.plusDays(1).atStartOfDay(Calendario.FUSO).toInstant())
                .stream()
                .map(d -> new Jogo(
                        d,
                        d.dataHora().atZone(Calendario.FUSO).toLocalDate(),
                        calculo.calcular(d).minutagem()))
                .toList();
    }

    private static ResumoDoAtleta resumir(
            AtletaDoElenco atleta, List<CargaTreino> sessoes, List<Jogo> jogos, LocalDate hoje) {
        List<JogoDisputado> vistos = jogos.stream()
                .map(j -> new JogoDisputado(
                        j.dados().partidaId(), j.data(), j.minutagem().minutosDe(atleta.id())))
                .toList();
        return new ResumoDoAtleta(
                atleta,
                sessoes.size(),
                sessoes.stream().mapToInt(CargaTreino::minutos).sum(),
                sessoes.stream().map(CargaTreino::carga).reduce(BigDecimal.ZERO, BigDecimal::add),
                ResumoDeJogos.de(vistos, hoje));
    }

    private void validarPeriodo(LocalDate de, LocalDate ate) {
        if (de.isAfter(ate)) {
            throw new IllegalArgumentException("o início do período é depois do fim");
        }
        if (ChronoUnit.DAYS.between(de, ate) + 1 > propriedades.periodoMaximoDias()) {
            throw new IllegalArgumentException("o período tem no máximo " + propriedades.periodoMaximoDias() + " dias");
        }
    }
}
