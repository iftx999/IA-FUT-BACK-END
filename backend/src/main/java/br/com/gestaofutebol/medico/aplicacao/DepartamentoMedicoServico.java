package br.com.gestaofutebol.medico.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.medico.dominio.AcessoDadoMedico;
import br.com.gestaofutebol.medico.dominio.AcessosDadoMedico;
import br.com.gestaofutebol.medico.dominio.Lesao;
import br.com.gestaofutebol.medico.dominio.LesaoAlterada;
import br.com.gestaofutebol.medico.dominio.Lesoes;
import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import br.com.gestaofutebol.medico.dominio.Tratamento;
import br.com.gestaofutebol.medico.dominio.Tratamentos;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lesões e tratamentos (dado de saúde). Somente o perfil MEDICO, também aqui além do controller.
 * Toda leitura do detalhe clínico grava um {@link AcessoDadoMedico} por atleta lido, na mesma
 * transação: sem trilha, sem leitura. Nada deste serviço vai para log (ver ADR 0006).
 */
@Service
@PreAuthorize("hasRole('MEDICO')")
public class DepartamentoMedicoServico {

    /** Sem filtro, a lista do departamento mostra quem ainda não foi liberado. */
    public static final Set<SituacaoLesao> ABERTAS = EnumSet.of(SituacaoLesao.ATIVA, SituacaoLesao.EM_RETORNO);

    private final Lesoes lesoes;
    private final Tratamentos tratamentos;
    private final AcessosDadoMedico acessos;
    private final Atletas atletas;
    private final ContextoDeClube contexto;
    private final Calendario calendario;
    private final Clock relogio;
    private final PublicadorDeEventos eventos;

    public DepartamentoMedicoServico(
            Lesoes lesoes,
            Tratamentos tratamentos,
            AcessosDadoMedico acessos,
            Atletas atletas,
            ContextoDeClube contexto,
            Calendario calendario,
            Clock relogio,
            PublicadorDeEventos eventos) {
        this.lesoes = lesoes;
        this.tratamentos = tratamentos;
        this.acessos = acessos;
        this.atletas = atletas;
        this.contexto = contexto;
        this.calendario = calendario;
        this.relogio = relogio;
        this.eventos = eventos;
    }

    /** Lesões nas situações pedidas (padrão: em aberto), da mais recente. Audita cada atleta da página. */
    @Transactional
    public Pagina<LesaoDetalhada> listar(UUID usuarioId, Set<SituacaoLesao> situacoes, PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        Pagina<Lesao> pagina = lesoes.nasSituacoes(clubeId, situacoes.isEmpty() ? ABERTAS : situacoes, pedido);
        List<LesaoDetalhada> itens = detalhar(clubeId, pagina.itens());
        auditar(clubeId, usuarioId, itens);
        return new Pagina<>(itens, pagina.pagina(), pagina.tamanho(), pagina.total());
    }

    /** Histórico clínico do atleta, da lesão mais recente. Audita a leitura. */
    @Transactional
    public List<LesaoDetalhada> doAtleta(UUID usuarioId, UUID atletaId) {
        UUID clubeId = contexto.clubeAtual();
        Atleta atleta = atleta(clubeId, atletaId);
        List<LesaoDetalhada> itens = detalhar(clubeId, lesoes.doAtleta(clubeId, atletaId));
        acessos.registrar(List.of(AcessoDadoMedico.de(clubeId, usuarioId, atleta.id(), Instant.now(relogio))));
        return itens;
    }

    /** Detalhe de uma lesão com os tratamentos. Audita a leitura. */
    @Transactional
    public LesaoDetalhada porId(UUID usuarioId, UUID lesaoId) {
        UUID clubeId = contexto.clubeAtual();
        LesaoDetalhada detalhe =
                detalhar(clubeId, List.of(lesao(clubeId, lesaoId))).getFirst();
        auditar(clubeId, usuarioId, List.of(detalhe));
        return detalhe;
    }

    /** Registra lesão ATIVA de um atleta ativo do clube. O status do atleta passa a LESIONADO. */
    @Transactional
    public LesaoDetalhada registrar(UUID atletaId, String tipo, LocalDate data, LocalDate previsaoRetorno) {
        UUID clubeId = contexto.clubeAtual();
        Atleta atleta = atleta(clubeId, atletaId);
        if (!atleta.ativo()) {
            throw new IllegalArgumentException("o atleta está inativo");
        }
        Lesao nova = lesoes.salvar(Lesao.registrar(clubeId, atletaId, tipo, data, previsaoRetorno, calendario.hoje()));
        eventos.publicar(
                new LesaoAlterada(clubeId, atletaId, nova.id(), nova.situacao(), nova.previsaoRetorno(), true));
        return new LesaoDetalhada(nova, atleta, List.of());
    }

    @Transactional
    public LesaoDetalhada atualizar(UUID lesaoId, String tipo, LocalDate data, LocalDate previsaoRetorno) {
        UUID clubeId = contexto.clubeAtual();
        Lesao atual = lesao(clubeId, lesaoId);
        boolean tratamentoAntes = tratamentos.dasLesoes(clubeId, List.of(lesaoId)).stream()
                .anyMatch(t -> data != null && t.inicio().isBefore(data));
        if (tratamentoAntes) {
            throw new IllegalArgumentException("há tratamento que começa antes da nova data da lesão");
        }
        lesoes.salvar(atual.comDados(tipo, data, previsaoRetorno, calendario.hoje()));
        return detalhar(clubeId, List.of(lesao(clubeId, lesaoId))).getFirst();
    }

    /** ATIVA, EM_RETORNO ou LIBERADA (alta). Muda o status do atleta na hora. */
    @Transactional
    public LesaoDetalhada mudarSituacao(UUID lesaoId, SituacaoLesao nova) {
        UUID clubeId = contexto.clubeAtual();
        Lesao alterada = lesoes.salvar(lesao(clubeId, lesaoId).mudarPara(nova, calendario.hoje()));
        eventos.publicar(new LesaoAlterada(
                clubeId, alterada.atletaId(), alterada.id(), alterada.situacao(), alterada.previsaoRetorno(), false));
        return detalhar(clubeId, List.of(lesao(clubeId, lesaoId))).getFirst();
    }

    @Transactional
    public LesaoDetalhada registrarTratamento(
            UUID lesaoId, String protocolo, LocalDate inicio, LocalDate fim, String responsavel) {
        UUID clubeId = contexto.clubeAtual();
        Lesao lesao = lesao(clubeId, lesaoId);
        tratamentos.salvar(Tratamento.iniciar(lesao, protocolo, inicio, fim, responsavel));
        return detalhar(clubeId, List.of(lesao)).getFirst();
    }

    @Transactional
    public LesaoDetalhada atualizarTratamento(
            UUID tratamentoId, String protocolo, LocalDate inicio, LocalDate fim, String responsavel) {
        UUID clubeId = contexto.clubeAtual();
        Tratamento atual = tratamentos
                .porId(clubeId, tratamentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Tratamento não encontrado."));
        Lesao lesao = lesao(clubeId, atual.lesaoId());
        tratamentos.salvar(atual.comDados(lesao, protocolo, inicio, fim, responsavel));
        return detalhar(clubeId, List.of(lesao)).getFirst();
    }

    private void auditar(UUID clubeId, UUID usuarioId, List<LesaoDetalhada> lidas) {
        Instant agora = Instant.now(relogio);
        Set<UUID> atletasLidos =
                lidas.stream().map(l -> l.atleta().id()).collect(Collectors.toCollection(LinkedHashSet::new));
        acessos.registrar(atletasLidos.stream()
                .map(atletaId -> AcessoDadoMedico.de(clubeId, usuarioId, atletaId, agora))
                .toList());
    }

    /** Uma consulta de atletas e uma de tratamentos para a lista inteira: sem N+1. */
    private List<LesaoDetalhada> detalhar(UUID clubeId, List<Lesao> lista) {
        if (lista.isEmpty()) {
            return List.of();
        }
        Map<UUID, Atleta> atletasPorId =
                atletas.porIds(clubeId, lista.stream().map(Lesao::atletaId).collect(Collectors.toSet())).stream()
                        .collect(Collectors.toMap(Atleta::id, Function.identity()));
        Map<UUID, List<Tratamento>> porLesao =
                tratamentos.dasLesoes(clubeId, ids(lista)).stream().collect(Collectors.groupingBy(Tratamento::lesaoId));
        return lista.stream()
                .map(l ->
                        new LesaoDetalhada(l, atletasPorId.get(l.atletaId()), porLesao.getOrDefault(l.id(), List.of())))
                .toList();
    }

    private static Collection<UUID> ids(List<Lesao> lista) {
        return lista.stream().map(Lesao::id).toList();
    }

    private Lesao lesao(UUID clubeId, UUID id) {
        return lesoes.porId(clubeId, id).orElseThrow(() -> new RecursoNaoEncontradoException("Lesão não encontrada."));
    }

    private Atleta atleta(UUID clubeId, UUID id) {
        return atletas.porId(clubeId, id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atleta não encontrado."));
    }
}
