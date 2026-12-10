package br.com.gestaofutebol.importacao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import br.com.gestaofutebol.importacao.dominio.Equivalencia;
import br.com.gestaofutebol.importacao.dominio.Equivalencias;
import br.com.gestaofutebol.importacao.dominio.ImportacoesDeColeta;
import br.com.gestaofutebol.importacao.dominio.ResultadoDaImportacao;
import br.com.gestaofutebol.importacao.dominio.SituacaoDaEquivalencia;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import br.com.gestaofutebol.ingestao.aplicacao.RegistroDeAcoes;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.TipoDeAcao;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fila de revisão do analista (T013): nomes da fonte que o sistema não ligou sozinho. Ligar ou ignorar
 * reimporta as coletas da fonte que esperavam por isso.
 */
@Service
@PreAuthorize("hasAnyRole('ANALISTA', 'GESTOR')")
public class RevisaoDeNomes {

    public record Opcao(UUID id, String nome) {}

    public record Pendente(Equivalencia equivalencia, String fonte, List<Opcao> sugestoes) {}

    public record Importacao(ResultadoDaImportacao resultado, String fonte) {}

    public static final int MAXIMO_DE_OPCOES = 20;

    private final Equivalencias equivalencias;
    private final ImportacoesDeColeta importacoes;
    private final CandidatosDoSistema candidatos;
    private final FontesDeDados fontes;
    private final ImportadorDeColeta importador;
    private final RegistroDeAcoes registro;
    private final ContextoDeClube contexto;
    private final PropriedadesDaImportacao propriedades;
    private final Clock relogio;

    public RevisaoDeNomes(
            Equivalencias equivalencias,
            ImportacoesDeColeta importacoes,
            CandidatosDoSistema candidatos,
            FontesDeDados fontes,
            ImportadorDeColeta importador,
            RegistroDeAcoes registro,
            ContextoDeClube contexto,
            PropriedadesDaImportacao propriedades,
            Clock relogio) {
        this.equivalencias = equivalencias;
        this.importacoes = importacoes;
        this.candidatos = candidatos;
        this.fontes = fontes;
        this.importador = importador;
        this.registro = registro;
        this.contexto = contexto;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Pagina<Pendente> pendentes(PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        Map<UUID, String> nomesDasFontes = nomesDasFontes(clubeId);
        return equivalencias
                .pendentes(clubeId, pedido)
                .map(e -> new Pendente(
                        e,
                        nomesDasFontes.getOrDefault(e.fonteId(), "Fonte"),
                        e.candidatos().stream()
                                .flatMap(id ->
                                        candidatos.nome(e.tipo(), clubeId, id).map(n -> new Opcao(id, n)).stream())
                                .toList()));
    }

    @Transactional(readOnly = true)
    public long contarPendentes() {
        return equivalencias.contarPendentes(contexto.clubeAtual());
    }

    /** Entidades do sistema do tipo, filtradas pelo trecho do nome (para o analista escolher). */
    @Transactional(readOnly = true)
    public List<Opcao> opcoes(TipoDeEntidade tipo, String busca) {
        if (!tipo.reconciliavel()) {
            throw new IllegalArgumentException("tipo sem revisão: " + tipo);
        }
        String trecho = TextoDeBusca.normalizar(busca);
        return candidatos.de(tipo, contexto.clubeAtual(), OptionalInt.empty()).stream()
                .filter(c -> TextoDeBusca.normalizar(c.nome()).contains(trecho))
                .sorted((a, b) -> a.nome().compareToIgnoreCase(b.nome()))
                .limit(MAXIMO_DE_OPCOES)
                .map(c -> new Opcao(c.id(), c.nome()))
                .toList();
    }

    @Transactional
    public Equivalencia ligar(UUID usuarioId, UUID equivalenciaId, UUID entidadeId) {
        UUID clubeId = contexto.clubeAtual();
        Equivalencia e = pendente(clubeId, equivalenciaId);
        String escolhido = candidatos
                .nome(e.tipo(), clubeId, entidadeId)
                .orElseThrow(() -> new IllegalArgumentException("escolha um item do sistema do mesmo tipo"));
        Equivalencia ligada = equivalencias.salvar(e.ligar(entidadeId, usuarioId, Instant.now(relogio)));
        registro.registrar(
                usuarioId, TipoDeAcao.LIGAR_NOME, equivalenciaId, "Ligou \"" + nomeNaFonte(e) + "\" a " + escolhido);
        reimportar(clubeId, e.fonteId());
        return ligada;
    }

    @Transactional
    public Equivalencia ignorar(UUID usuarioId, UUID equivalenciaId) {
        UUID clubeId = contexto.clubeAtual();
        Equivalencia e = pendente(clubeId, equivalenciaId);
        Equivalencia ignorada = equivalencias.salvar(e.ignorar(usuarioId, Instant.now(relogio)));
        registro.registrar(
                usuarioId,
                TipoDeAcao.IGNORAR_NOME,
                equivalenciaId,
                "Marcou \"" + nomeNaFonte(e) + "\" como sem correspondência no sistema");
        reimportar(clubeId, e.fonteId());
        return ignorada;
    }

    @Transactional(readOnly = true)
    public Pagina<Importacao> importacoes(PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        Map<UUID, String> nomesDasFontes = nomesDasFontes(clubeId);
        return importacoes
                .listar(clubeId, pedido)
                .map(r -> new Importacao(r, nomesDasFontes.getOrDefault(r.fonteId(), "Fonte")));
    }

    private static String nomeNaFonte(Equivalencia e) {
        return e.nomeNaFonte() == null ? e.idExterno() : e.nomeNaFonte();
    }

    private Equivalencia pendente(UUID clubeId, UUID id) {
        Equivalencia e = equivalencias
                .porId(clubeId, id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Nome em revisão não encontrado."));
        if (e.situacao() != SituacaoDaEquivalencia.PENDENTE) {
            throw new IllegalArgumentException("este nome já foi resolvido");
        }
        return e;
    }

    /** Das mais antigas para as mais novas: o dado mais recente da fonte prevalece. */
    private void reimportar(UUID clubeId, UUID fonteId) {
        List<UUID> coletas = new ArrayList<>(importacoes.comPendencias(clubeId, fonteId, propriedades.reimportarAte()));
        java.util.Collections.reverse(coletas);
        for (UUID coleta : coletas) {
            importador.importar(clubeId, coleta, fonteId);
        }
    }

    private Map<UUID, String> nomesDasFontes(UUID clubeId) {
        return fontes.doClube(clubeId).stream()
                .collect(Collectors.toMap(FonteDados::id, FonteDados::nome, (a, b) -> a));
    }
}
