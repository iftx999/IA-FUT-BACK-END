package br.com.gestaofutebol.adversario.aplicacao;

import br.com.gestaofutebol.adversario.dominio.CalculoDoDossie;
import br.com.gestaofutebol.adversario.dominio.DossieDoAdversario;
import br.com.gestaofutebol.adversario.dominio.DossieGerado;
import br.com.gestaofutebol.adversario.dominio.DossiesDoAdversario;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gera e consulta o dossiê do adversário de uma partida do clube (T024). */
@Service
@EnableConfigurationProperties(PropriedadesDoAdversario.class)
public class DossieDoAdversarioServico {

    private static final String LEITORES = "hasAnyRole('GESTOR', 'COMISSAO_TECNICA', 'ANALISTA')";

    private static final List<TipoDeFato> TIPOS_DO_DOSSIE = List.of(
            TipoDeFato.LESAO_INFORMADA,
            TipoDeFato.SUSPENSAO,
            TipoDeFato.RETORNO,
            TipoDeFato.PROVAVEL_ESCALACAO,
            TipoDeFato.MUDANCA_TATICA,
            TipoDeFato.PENALTI,
            TipoDeFato.ESCALACAO);

    private final Partidas partidas;
    private final Clubes clubes;
    private final Times times;
    private final FatosVerificados fatos;
    private final DossiesDoAdversario dossies;
    private final ContextoDeClube contexto;
    private final CalculoDoDossie calculo;

    public DossieDoAdversarioServico(
            Partidas partidas,
            Clubes clubes,
            Times times,
            FatosVerificados fatos,
            DossiesDoAdversario dossies,
            ContextoDeClube contexto,
            PropriedadesDoAdversario propriedades) {
        this.partidas = partidas;
        this.clubes = clubes;
        this.times = times;
        this.fatos = fatos;
        this.dossies = dossies;
        this.contexto = contexto;
        this.calculo = new CalculoDoDossie(propriedades.jogosNaForma(), propriedades.minimoDePenaltis());
    }

    /**
     * Calcula o dossiê com os dados de agora e grava como a versão seguinte.
     *
     * @param geradoPor nulo quando o sistema gera sozinho
     * @throws IllegalArgumentException se o clube não joga a partida
     */
    @Transactional
    @PreAuthorize(LEITORES)
    public DossieGerado gerar(UUID partidaId, UUID geradoPor) {
        return gerarSemChecarPerfil(partidaId, geradoPor);
    }

    /**
     * Como {@link #gerar}, sem checar o perfil: para quem já checou (o relatório) ou para o sistema, que
     * gera sozinho depois do jogo (T026). Nunca exponha numa rota.
     */
    @Transactional
    public DossieGerado gerarSemChecarPerfil(UUID partidaId, UUID geradoPor) {
        UUID clubeId = contexto.clubeAtual();
        Partida partida =
                partidas.porId(clubeId, partidaId).orElseThrow(() -> new RecursoNaoEncontradoException("partida"));
        Clube clube = clubes.porId(clubeId).orElseThrow(() -> new RecursoNaoEncontradoException("clube"));
        UUID adversario = adversarioDe(partida, clube.timeId());
        return dossies.gravar(clubeId, calcular(clubeId, partida, adversario), geradoPor);
    }

    /**
     * Os mesmos números do dossiê para qualquer um dos dois times da partida, sem gravar: o cruzamento
     * (T030) compara o adversário com o próprio clube. Para uso dos serviços do módulo.
     */
    DossieDoAdversario calcular(UUID clubeId, Partida partida, UUID time) {
        String nome = times.porId(time).map(Time::nome).orElseThrow();
        List<Partida> doTime = partidas.doTime(clubeId, time, List.of(partida.competicaoId()));
        Map<UUID, List<UUID>> doResultado =
                fatos.porEntidades(clubeId, doTime.stream().map(Partida::id).toList()).stream()
                        .filter(f -> f.tipo() == TipoDeFato.RESULTADO)
                        .collect(Collectors.groupingBy(
                                FatoVerificado::entidadeId,
                                Collectors.mapping(FatoVerificado::id, Collectors.toList())));
        var entrada = new CalculoDoDossie.Entrada(
                partida,
                time,
                nome,
                doTime,
                doResultado,
                fatos.doTime(clubeId, time, TIPOS_DO_DOSSIE),
                nomesDosTimes(doTime));
        return calculo.calcular(entrada);
    }

    @Transactional(readOnly = true)
    @PreAuthorize(LEITORES)
    public Pagina<DossieGerado> versoes(UUID partidaId, PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        partidas.porId(clubeId, partidaId).orElseThrow(() -> new RecursoNaoEncontradoException("partida"));
        return dossies.daPartida(clubeId, partidaId, pedido);
    }

    @Transactional(readOnly = true)
    @PreAuthorize(LEITORES)
    public DossieGerado porId(UUID id) {
        return dossies.porId(contexto.clubeAtual(), id).orElseThrow(() -> new RecursoNaoEncontradoException("dossiê"));
    }

    /** Uma consulta para os nomes de todos os times das partidas. */
    private Map<UUID, String> nomesDosTimes(List<Partida> doAdversario) {
        Set<UUID> ids = new HashSet<>();
        doAdversario.forEach(p -> {
            ids.add(p.mandanteId());
            ids.add(p.visitanteId());
        });
        return times.porIds(ids).stream().collect(Collectors.toMap(Time::id, Time::nome));
    }

    static UUID adversarioDe(Partida partida, UUID timeDoClube) {
        if (partida.mandanteId().equals(timeDoClube)) {
            return partida.visitanteId();
        }
        if (partida.visitanteId().equals(timeDoClube)) {
            return partida.mandanteId();
        }
        throw new IllegalArgumentException("o clube não joga esta partida");
    }
}
