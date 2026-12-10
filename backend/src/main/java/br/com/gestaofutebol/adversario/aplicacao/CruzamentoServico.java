package br.com.gestaofutebol.adversario.aplicacao;

import br.com.gestaofutebol.adversario.dominio.CalculoDoCruzamento;
import br.com.gestaofutebol.adversario.dominio.CalculoDoCruzamento.EscalacaoDoClube;
import br.com.gestaofutebol.adversario.dominio.CalculoDoCruzamento.JogoDoClube;
import br.com.gestaofutebol.adversario.dominio.CalculoDoDossie;
import br.com.gestaofutebol.adversario.dominio.Cruzamento;
import br.com.gestaofutebol.adversario.dominio.DossieDoAdversario;
import br.com.gestaofutebol.adversario.dominio.Origem;
import br.com.gestaofutebol.adversario.dominio.Selos;
import br.com.gestaofutebol.adversario.dominio.SituacaoNoElenco;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.fadiga.aplicacao.FadigaServico;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import br.com.gestaofutebol.tatica.dominio.Escalacoes;
import br.com.gestaofutebol.tatica.dominio.Formacao;
import br.com.gestaofutebol.tatica.dominio.Formacoes;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

/**
 * Reúne os dados do {@link CalculoDoCruzamento} (T030): os dois times na competição, a escalação provável do
 * adversário, e do próprio elenco só posição, status, fadiga e a escalação salva para o jogo. Uso interno do
 * relatório: quem chama já checou o perfil e está na transação do clube.
 */
@Service
class CruzamentoServico {

    private final DossieDoAdversarioServico dossies;
    private final EscalacaoProvavelServico escalacaoDoAdversario;
    private final Partidas partidas;
    private final FatosVerificados fatos;
    private final FadigaServico fadiga;
    private final Escalacoes escalacoes;
    private final Formacoes formacoes;
    private final Calendario calendario;
    private final CalculoDoCruzamento calculo;

    CruzamentoServico(
            DossieDoAdversarioServico dossies,
            EscalacaoProvavelServico escalacaoDoAdversario,
            Partidas partidas,
            FatosVerificados fatos,
            FadigaServico fadiga,
            Escalacoes escalacoes,
            Formacoes formacoes,
            Calendario calendario,
            PropriedadesDoAdversario propriedades) {
        this.dossies = dossies;
        this.escalacaoDoAdversario = escalacaoDoAdversario;
        this.partidas = partidas;
        this.fatos = fatos;
        this.fadiga = fadiga;
        this.escalacoes = escalacoes;
        this.formacoes = formacoes;
        this.calendario = calendario;
        this.calculo = new CalculoDoCruzamento(
                propriedades.cruzamento().minimoDeJogos(),
                propriedades.cruzamento().diferencaDeGols());
    }

    Cruzamento calcular(
            UUID clubeId, DossieDoAdversario adversario, List<Atleta> ativos, Map<UUID, SituacaoNoElenco> situacoes) {
        Partida partida = partidas.porId(clubeId, adversario.partidaId()).orElseThrow();
        boolean mandante = !partida.mandanteId().equals(adversario.adversarioId());
        UUID timeDoClube = mandante ? partida.mandanteId() : partida.visitanteId();
        DossieDoAdversario doClube = dossies.calcular(clubeId, partida, timeDoClube);

        List<UUID> usadas = java.util.stream.Stream.concat(
                        doClube.geral().origens().stream(), adversario.geral().origens().stream())
                .filter(o -> o.tipo() == Origem.Tipo.PARTIDA)
                .map(Origem::id)
                .distinct()
                .toList();
        // Como no campo tático: a fadiga na data do jogo; com o jogo encerrado, a de hoje.
        LocalDate dia = partida.situacao() == SituacaoPartida.ENCERRADA
                ? calendario.hoje()
                : partida.dataHora().atZone(Calendario.FUSO).toLocalDate();
        FadigaServico.Avaliacoes avaliacoes = fadiga.avaliarDoClube(clubeId, dia);
        Map<UUID, NivelDeFadiga> niveis = avaliacoes.atletas().stream()
                .collect(Collectors.toMap(
                        FadigaServico.FadigaDoAtleta::atletaId,
                        f -> f.avaliacao().nivel()));

        return calculo.calcular(new CalculoDoCruzamento.Entrada(
                adversario,
                mandante,
                mandante ? doClube.comoMandante() : doClube.comoVisitante(),
                seloDasPartidas(clubeId, usadas),
                escalacaoDoAdversario.calcularSemChecarPerfil(partida.id()),
                ativos.stream()
                        .map(a -> new CalculoDoCruzamento.Atleta(
                                a.id(),
                                a.nome(),
                                a.posicao(),
                                situacoes.get(a.id()),
                                niveis.getOrDefault(a.id(), NivelDeFadiga.NAO_CALCULADO)))
                        .toList(),
                avaliacoes.regrasSugeridas(),
                escalacaoDoClube(clubeId, partida.id()),
                jogosDoClube(clubeId, partida, timeDoClube)));
    }

    /** Selo do resultado de cada partida: o melhor entre os fatos de resultado; sem fato, não confirmado. */
    Map<UUID, SeloDoRelatorio> seloDasPartidas(UUID clubeId, List<UUID> partidasUsadas) {
        Map<UUID, List<SeloDoRelatorio>> porPartida = fatos.porEntidades(clubeId, partidasUsadas).stream()
                .filter(f -> f.tipo() == TipoDeFato.RESULTADO)
                .collect(Collectors.groupingBy(
                        FatoVerificado::entidadeId,
                        Collectors.mapping(f -> SeloDoRelatorio.de(f.confianca(), f.situacao()), Collectors.toList())));
        Map<UUID, SeloDoRelatorio> selos = new HashMap<>();
        porPartida.forEach((partida, lista) -> selos.put(partida, Selos.maisForte(lista)));
        return selos;
    }

    /** A que o clube salvou para este jogo; nula se não há (nunca a do jogo anterior, que seria palpite). */
    private EscalacaoDoClube escalacaoDoClube(UUID clubeId, UUID partidaId) {
        return escalacoes
                .daPartida(clubeId, partidaId)
                .flatMap(e -> formacoes
                        .porCodigo(e.formacao())
                        .map(f -> new EscalacaoDoClube(e.formacao(), titulares(e.titulares(), f))))
                .orElse(null);
    }

    private static List<CalculoDoCruzamento.Titular> titulares(List<UUID> titulares, Formacao f) {
        return IntStream.range(0, titulares.size())
                .mapToObj(i -> new CalculoDoCruzamento.Titular(
                        titulares.get(i), f.vagas().get(i).x(), f.vagas().get(i).y()))
                .toList();
    }

    /** Jogos encerrados do clube na competição antes deste, com a formação que o oponente usou em cada um. */
    private List<JogoDoClube> jogosDoClube(UUID clubeId, Partida partida, UUID timeDoClube) {
        List<Partida> jogos = partidas.doTime(clubeId, timeDoClube, List.of(partida.competicaoId())).stream()
                .filter(p -> p.situacao() == SituacaoPartida.ENCERRADA
                        && p.placar() != null
                        && p.dataHora().isBefore(partida.dataHora())
                        && !p.id().equals(partida.id()))
                .toList();
        Collection<UUID> ids = jogos.stream().map(Partida::id).toList();
        List<FatoVerificado> dosOponentes = fatos.dasPartidas(clubeId, ids, List.of(TipoDeFato.ESCALACAO)).stream()
                .filter(f -> !f.times().contains(timeDoClube))
                .toList();
        return CalculoDoDossie.comFormacaoDoOponente(jogos, timeDoClube, dosOponentes);
    }
}
