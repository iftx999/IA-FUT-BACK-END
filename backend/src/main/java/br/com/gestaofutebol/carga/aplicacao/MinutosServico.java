package br.com.gestaofutebol.carga.aplicacao;

import br.com.gestaofutebol.carga.dominio.CargaAlterada;
import br.com.gestaofutebol.carga.dominio.DadosDaPartida;
import br.com.gestaofutebol.carga.dominio.Minutagem;
import br.com.gestaofutebol.carga.dominio.PartidasParaMinutos;
import br.com.gestaofutebol.carga.dominio.Substituicao;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Duração e substituições de uma partida do clube, e os minutos que resultam delas. */
@Service
public class MinutosServico {

    private final PartidasParaMinutos partidas;
    private final CalculoDeMinutos calculo;
    private final ContextoDeClube contexto;
    private final PublicadorDeEventos eventos;

    public MinutosServico(
            PartidasParaMinutos partidas,
            CalculoDeMinutos calculo,
            ContextoDeClube contexto,
            PublicadorDeEventos eventos) {
        this.partidas = partidas;
        this.calculo = calculo;
        this.contexto = contexto;
        this.eventos = eventos;
    }

    @Transactional(readOnly = true)
    public MinutosDaPartida obter(UUID partidaId) {
        DadosDaPartida dados = buscar(partidaId);
        if (!dados.comEscalacao()) {
            return new MinutosDaPartida(
                    partidaId,
                    false,
                    false,
                    calculo.duracao(dados),
                    dados.duracao() != null,
                    List.of(),
                    List.of(),
                    List.of(),
                    null);
        }
        var c = calculo.calcular(dados);
        return new MinutosDaPartida(
                partidaId,
                true,
                iniciada(dados),
                c.minutagem().duracao(),
                dados.duracao() != null,
                c.minutagem().participacoes(),
                dados.substituicoes(),
                dados.reservas(),
                c.inconsistencia());
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA', 'PREPARACAO_FISICA')")
    @Transactional
    public MinutosDaPartida registrar(UUID partidaId, int duracao, List<Substituicao> substituicoes) {
        UUID clubeId = contexto.clubeAtual();
        DadosDaPartida dados = buscar(partidaId);
        if (!dados.comEscalacao()) {
            throw new ConflitoException("Salve a escalação da partida antes de registrar os minutos.");
        }
        if (!iniciada(dados)) {
            throw new ConflitoException("Os minutos só podem ser registrados depois que a partida começa.");
        }
        Minutagem.calcular(
                dados.titulares(),
                dados.reservas(),
                duracao,
                substituicoes,
                dados.expulsoes(),
                calculo.maximoDeSubstituicoes());
        partidas.salvarMinutagem(clubeId, partidaId, duracao, substituicoes);
        eventos.publicar(new CargaAlterada(clubeId));
        return obter(partidaId);
    }

    private DadosDaPartida buscar(UUID partidaId) {
        return partidas.daPartida(contexto.clubeAtual(), partidaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Partida"));
    }

    private static boolean iniciada(DadosDaPartida d) {
        return d.situacao() == DadosDaPartida.Situacao.EM_ANDAMENTO
                || d.situacao() == DadosDaPartida.Situacao.ENCERRADA;
    }
}
