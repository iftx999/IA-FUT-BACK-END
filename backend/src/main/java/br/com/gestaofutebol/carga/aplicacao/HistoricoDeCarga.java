package br.com.gestaofutebol.carga.aplicacao;

import br.com.gestaofutebol.carga.dominio.AtletaDoElenco;
import br.com.gestaofutebol.carga.dominio.CargaTreino;
import br.com.gestaofutebol.carga.dominio.CargasDeTreino;
import br.com.gestaofutebol.carga.dominio.ElencoParaCarga;
import br.com.gestaofutebol.carga.dominio.JogoDisputado;
import br.com.gestaofutebol.carga.dominio.Minutagem;
import br.com.gestaofutebol.carga.dominio.PartidasParaMinutos;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dados de entrada de outros módulos (fadiga, T017): jogos e treinos de cada atleta do elenco ativo
 * num período, mais o que falta para o período estar completo. Sem checagem de perfil: quem chama
 * decide quem vê o resultado. Roda no clube do contexto.
 */
@Service
public class HistoricoDeCarga {

    /** Jogos do clube vistos pelo atleta (0 minuto = não jogou) e as sessões de treino dele. */
    public record DoAtleta(AtletaDoElenco atleta, List<JogoDisputado> jogos, List<CargaTreino> sessoes) {}

    /**
     * @param partidasSemEscalacao datas das partidas encerradas sem escalação (minutos desconhecidos)
     * @param diasComCarga dias em que o clube lançou carga para algum atleta
     */
    public record Periodo(
            LocalDate de,
            LocalDate ate,
            List<DoAtleta> atletas,
            List<LocalDate> partidasSemEscalacao,
            Set<LocalDate> diasComCarga) {}

    private final ElencoParaCarga elenco;
    private final CargasDeTreino cargas;
    private final PartidasParaMinutos partidas;
    private final CalculoDeMinutos calculo;

    public HistoricoDeCarga(
            ElencoParaCarga elenco, CargasDeTreino cargas, PartidasParaMinutos partidas, CalculoDeMinutos calculo) {
        this.elenco = elenco;
        this.cargas = cargas;
        this.partidas = partidas;
        this.calculo = calculo;
    }

    @Transactional(readOnly = true)
    public Periodo doPeriodo(UUID clubeId, LocalDate de, LocalDate ate) {
        Instant inicio = de.atStartOfDay(Calendario.FUSO).toInstant();
        Instant fim = ate.plusDays(1).atStartOfDay(Calendario.FUSO).toInstant();
        record Jogo(UUID partidaId, LocalDate data, Minutagem minutagem) {}
        List<Jogo> jogos = partidas.encerradasComEscalacao(clubeId, inicio, fim).stream()
                .map(d -> new Jogo(
                        d.partidaId(),
                        d.dataHora().atZone(Calendario.FUSO).toLocalDate(),
                        calculo.calcular(d).minutagem()))
                .toList();
        List<CargaTreino> todas = cargas.doPeriodo(clubeId, null, de, ate);
        Map<UUID, List<CargaTreino>> porAtleta = todas.stream().collect(Collectors.groupingBy(CargaTreino::atletaId));
        List<DoAtleta> atletas = elenco.ativos(clubeId).stream()
                .map(a -> new DoAtleta(
                        a,
                        jogos.stream()
                                .map(j -> new JogoDisputado(
                                        j.partidaId(), j.data(), j.minutagem().minutosDe(a.id())))
                                .toList(),
                        porAtleta.getOrDefault(a.id(), List.of())))
                .toList();
        List<LocalDate> semEscalacao = partidas.encerradasSemEscalacao(clubeId, inicio, fim).stream()
                .map(i -> i.atZone(Calendario.FUSO).toLocalDate())
                .toList();
        Set<LocalDate> diasComCarga = todas.stream().map(CargaTreino::data).collect(Collectors.toSet());
        return new Periodo(de, ate, atletas, semEscalacao, diasComCarga);
    }
}
