package br.com.gestaofutebol.verificacao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados;
import br.com.gestaofutebol.verificacao.dominio.FiltroDeFatos;
import br.com.gestaofutebol.verificacao.dominio.HistoricoDoFato;
import br.com.gestaofutebol.verificacao.dominio.NivelDeConfianca;
import br.com.gestaofutebol.verificacao.dominio.SituacaoDoFato;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta de fatos do analista (T014): filtros e caminho do fato até a coleta que o originou. */
@Service
@PreAuthorize("hasAnyRole('ANALISTA', 'GESTOR')")
public class ConsultaDeFatos {

    /**
     * @param historico do mais antigo ao mais recente
     * @param relacionados outros fatos do mesmo assunto (as outras fontes), do mais recente
     */
    public record Detalhe(
            FatoVerificado fato,
            List<ColetaBruta> coletas,
            List<HistoricoDoFato> historico,
            List<FatoVerificado> relacionados) {}

    private final FatosVerificados fatos;
    private final ColetasBrutas coletas;
    private final ContextoDeClube contexto;

    public ConsultaDeFatos(FatosVerificados fatos, ColetasBrutas coletas, ContextoDeClube contexto) {
        this.fatos = fatos;
        this.coletas = coletas;
        this.contexto = contexto;
    }

    /** Período em dias do calendário de Brasília, pela data da coleta, com as duas pontas inclusas. */
    @Transactional(readOnly = true)
    public Pagina<FatoVerificado> buscar(
            TipoDeFato tipo,
            UUID timeId,
            NivelDeConfianca confianca,
            SituacaoDoFato situacao,
            LocalDate de,
            LocalDate ate,
            PedidoPagina pedido) {
        if (de != null && ate != null && ate.isBefore(de)) {
            throw new IllegalArgumentException("o fim do período vem antes do início");
        }
        var filtro = new FiltroDeFatos(
                tipo, timeId, confianca, situacao, inicioDoDia(de), inicioDoDia(ate == null ? null : ate.plusDays(1)));
        return fatos.buscar(contexto.clubeAtual(), filtro, pedido);
    }

    @Transactional(readOnly = true)
    public Detalhe detalhe(UUID id) {
        UUID clubeId = contexto.clubeAtual();
        FatoVerificado fato = fatos.porId(clubeId, id).orElseThrow(() -> new RecursoNaoEncontradoException("fato"));
        List<ColetaBruta> origem = fatos.coletasDe(clubeId, id).stream()
                .map(c -> coletas.porId(clubeId, c))
                .flatMap(Optional::stream)
                .toList();
        return new Detalhe(fato, origem, fatos.historico(clubeId, id), fatos.relacionados(clubeId, id));
    }

    private static Instant inicioDoDia(LocalDate dia) {
        return dia == null ? null : dia.atStartOfDay(Calendario.FUSO).toInstant();
    }
}
