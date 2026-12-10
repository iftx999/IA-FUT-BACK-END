package br.com.gestaofutebol.adversario.aplicacao;

import br.com.gestaofutebol.adversario.dominio.CalculoDaEscalacaoProvavel;
import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel;
import br.com.gestaofutebol.adversario.dominio.Metrica;
import br.com.gestaofutebol.adversario.dominio.Origem;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.calendario.dominio.Rodada;
import br.com.gestaofutebol.calendario.dominio.Rodadas;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Escalação provável do adversário de uma partida do clube (T029). Calculada na consulta, nunca gravada. */
@Service
public class EscalacaoProvavelServico {

    private static final List<TipoDeFato> TIPOS = List.of(
            TipoDeFato.ESCALACAO,
            TipoDeFato.CARTAO,
            TipoDeFato.LESAO_INFORMADA,
            TipoDeFato.SUSPENSAO,
            TipoDeFato.RETORNO,
            TipoDeFato.PROVAVEL_ESCALACAO);

    private final Partidas partidas;
    private final Rodadas rodadas;
    private final Competicoes competicoes;
    private final Clubes clubes;
    private final Times times;
    private final FatosVerificados fatos;
    private final ContextoDeClube contexto;
    private final CalculoDaEscalacaoProvavel calculo;

    EscalacaoProvavelServico(
            Partidas partidas,
            Rodadas rodadas,
            Competicoes competicoes,
            Clubes clubes,
            Times times,
            FatosVerificados fatos,
            ContextoDeClube contexto,
            PropriedadesDoAdversario propriedades) {
        this.partidas = partidas;
        this.rodadas = rodadas;
        this.competicoes = competicoes;
        this.clubes = clubes;
        this.times = times;
        this.fatos = fatos;
        this.contexto = contexto;
        this.calculo =
                new CalculoDaEscalacaoProvavel(propriedades.escalacaoProvavel().jogosDeHistorico());
    }

    /** A escalação e os fatos que ela cita, para a tela mostrar a fonte de cada dado. */
    public record Consulta(EscalacaoProvavel escalacao, List<FatoVerificado> fatos) {}

    /**
     * Quem lê é quem lê o relatório do adversário (regra do clube, T028).
     *
     * @throws IllegalArgumentException se o clube não joga a partida
     */
    @Transactional(readOnly = true)
    @PreAuthorize("@permissaoDoRelatorio.podeLer(authentication)")
    public Consulta daPartida(UUID partidaId) {
        EscalacaoProvavel escalacao = calcular(partidaId);
        return new Consulta(
                escalacao,
                fatos.porIds(
                        contexto.clubeAtual(),
                        escalacao.todasAsOrigens().stream()
                                .filter(o -> o.tipo() == Origem.Tipo.FATO)
                                .map(Origem::id)
                                .toList()));
    }

    /** Como {@link #daPartida}, sem checar o perfil: para o monitor. Nunca exponha numa rota. */
    @Transactional(readOnly = true)
    public EscalacaoProvavel calcularSemChecarPerfil(UUID partidaId) {
        return calcular(partidaId);
    }

    /** Suspensos e pendurados do adversário pelos cartões, para o relatório. Nunca exponha numa rota. */
    @Transactional(readOnly = true)
    public Metrica<List<CalculoDaEscalacaoProvavel.JogadorComCartoes>> cartoesSemChecarPerfil(UUID partidaId) {
        return calculo.cartoes(entrada(partidaId));
    }

    private EscalacaoProvavel calcular(UUID partidaId) {
        return calculo.calcular(entrada(partidaId));
    }

    private CalculoDaEscalacaoProvavel.Entrada entrada(UUID partidaId) {
        UUID clubeId = contexto.clubeAtual();
        Partida partida =
                partidas.porId(clubeId, partidaId).orElseThrow(() -> new RecursoNaoEncontradoException("partida"));
        Clube clube = clubes.porId(clubeId).orElseThrow(() -> new RecursoNaoEncontradoException("clube"));
        UUID adversario = DossieDoAdversarioServico.adversarioDe(partida, clube.timeId());
        Competicao competicao = competicoes
                .porId(clubeId, partida.competicaoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("competição"));
        List<Partida> doAdversario = partidas.doTime(clubeId, adversario, List.of(competicao.id()));
        Map<UUID, Integer> numeros =
                rodadas
                        .porIds(
                                clubeId,
                                doAdversario.stream().map(Partida::rodadaId).collect(Collectors.toSet()))
                        .stream()
                        .collect(Collectors.toMap(Rodada::id, Rodada::numero));
        return new CalculoDaEscalacaoProvavel.Entrada(
                partida,
                adversario,
                times.porId(adversario).map(Time::nome).orElseThrow(),
                competicao.regulamento(),
                doAdversario,
                doAdversario.stream()
                        .filter(p -> numeros.containsKey(p.rodadaId()))
                        .collect(Collectors.toMap(Partida::id, p -> numeros.get(p.rodadaId()))),
                fatos.doTime(clubeId, adversario, TIPOS));
    }
}
