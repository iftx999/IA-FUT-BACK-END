package br.com.gestaofutebol.adversario.aplicacao;

import br.com.gestaofutebol.adversario.dominio.AtletaDoClube;
import br.com.gestaofutebol.adversario.dominio.DossieDoAdversario;
import br.com.gestaofutebol.adversario.dominio.DossieGerado;
import br.com.gestaofutebol.adversario.dominio.MontagemDoRelatorio;
import br.com.gestaofutebol.adversario.dominio.MontagemDoRelatorio.FatoDeEscalacao;
import br.com.gestaofutebol.adversario.dominio.MudancasNoRelatorio;
import br.com.gestaofutebol.adversario.dominio.Origem;
import br.com.gestaofutebol.adversario.dominio.PlanoDoRelatorio;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario;
import br.com.gestaofutebol.adversario.dominio.RelatorioGerado;
import br.com.gestaofutebol.adversario.dominio.RelatoriosDoAdversario;
import br.com.gestaofutebol.adversario.dominio.SituacaoNoElenco;
import br.com.gestaofutebol.adversario.dominio.ValidacaoDoRelatorio;
import br.com.gestaofutebol.adversario.dominio.ValidacaoDoRelatorio.RelatorioRecusadoException;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.elenco.aplicacao.StatusDoAtletaServico;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.elenco.dominio.FiltroDeAtletas;
import br.com.gestaofutebol.ia.dominio.PedidoDeRelatorio;
import br.com.gestaofutebol.ia.dominio.RelatorioRedigido;
import br.com.gestaofutebol.ia.dominio.RespostaDaIaRejeitadaException;
import br.com.gestaofutebol.ia.dominio.ServicoDeIa;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Gera o relatório do adversário (T025): dossiê novo, itens com selo, texto do LLM, validação e
 * publicação versionada. O LLM é chamado fora de transação; relatório recusado não é gravado.
 *
 * <p>Do próprio elenco só sai o status (lesionado, em retorno, suspenso, pendurado), nunca o detalhe
 * clínico (ADR 0006): o status vem do {@link StatusDoAtletaServico}, que não expõe a lesão.
 */
@Service
public class RelatorioDoAdversarioServico {

    private static final String LEITORES = "hasAnyRole('GESTOR', 'COMISSAO_TECNICA', 'ANALISTA')";

    /** Ler o relatório: os três perfis de sempre e os que o clube liberou (T028). */
    private static final String LEITURA = LEITORES + " or @permissaoDoRelatorio.podeLer(authentication)";

    private static final Logger log = LoggerFactory.getLogger(RelatorioDoAdversarioServico.class);

    /** Limite técnico do pedido ao serviço de IA (cada seção aceita até 100 itens). */
    private static final int ESCALACOES_NO_RELATORIO = 20;

    private static final Set<TipoDeFato> DE_ESCALACAO =
            Set.of(TipoDeFato.PROVAVEL_ESCALACAO, TipoDeFato.MUDANCA_TATICA);
    private static final DateTimeFormatter QUANDO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(Calendario.FUSO);

    private final DossieDoAdversarioServico dossies;
    private final EscalacaoProvavelServico escalacoes;
    private final CruzamentoServico cruzamentos;
    private final FatosVerificados fatos;
    private final Atletas atletas;
    private final StatusDoAtletaServico status;
    private final Partidas partidas;
    private final Times times;
    private final ServicoDeIa ia;
    private final RelatoriosDoAdversario relatorios;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final MontagemDoRelatorio montagem = new MontagemDoRelatorio(Calendario.FUSO);
    private final ValidacaoDoRelatorio validacao = new ValidacaoDoRelatorio();

    public RelatorioDoAdversarioServico(
            DossieDoAdversarioServico dossies,
            EscalacaoProvavelServico escalacoes,
            CruzamentoServico cruzamentos,
            FatosVerificados fatos,
            Atletas atletas,
            StatusDoAtletaServico status,
            Partidas partidas,
            Times times,
            ServicoDeIa ia,
            RelatoriosDoAdversario relatorios,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes) {
        this.dossies = dossies;
        this.escalacoes = escalacoes;
        this.cruzamentos = cruzamentos;
        this.fatos = fatos;
        this.atletas = atletas;
        this.status = status;
        this.partidas = partidas;
        this.times = times;
        this.ia = ia;
        this.relatorios = relatorios;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
    }

    /**
     * Gera o dossiê de agora, pede o texto ao LLM, valida e publica como a versão seguinte.
     *
     * @param geradoPor nulo quando o sistema gera sozinho (T026)
     * @throws RespostaDaIaRejeitadaException se o texto não passou na validação (nada é publicado)
     */
    @PreAuthorize(LEITORES)
    public RelatorioGerado gerar(UUID partidaId, UUID geradoPor) {
        return gerarSemChecarPerfil(partidaId, geradoPor, r -> {});
    }

    /**
     * Como {@link #gerar}, sem checar o perfil, para o sistema (T026). {@code naMesmaTransacao} roda na
     * transação que grava o relatório: o que ele gravar (e os eventos que publicar) existe se e só se o
     * relatório existe. Nunca exponha numa rota.
     */
    public RelatorioGerado gerarSemChecarPerfil(
            UUID partidaId, UUID geradoPor, java.util.function.Consumer<RelatorioGerado> naMesmaTransacao) {
        UUID clubeId = contexto.clubeAtual();
        Preparo preparo = transacao.execute(s -> preparar(clubeId, partidaId, geradoPor));
        PlanoDoRelatorio plano = preparo.plano();
        RelatorioRedigido redigido = plano.paraRedigir().isEmpty() ? null : ia.gerarRelatorio(preparo.pedido());
        RelatorioDoAdversario relatorio;
        try {
            relatorio = validacao.validar(plano, redigido);
        } catch (RelatorioRecusadoException e) {
            // Os motivos citam posições e números, nunca o texto do LLM.
            log.warn("Relatório do adversário recusado na validação: {}", e.motivos());
            throw new RespostaDaIaRejeitadaException("o relatório falhou na validação e não foi publicado");
        }
        if (relatorio.paragrafosRemovidos() > 0) {
            log.info(
                    "Relatório do adversário: {} parágrafo(s) sem citação removido(s)",
                    relatorio.paragrafosRemovidos());
        }
        return transacao.execute(s -> {
            RelatorioGerado gravado = relatorios.gravar(clubeId, relatorio, geradoPor);
            naMesmaTransacao.accept(gravado);
            return gravado;
        });
    }

    @Transactional(readOnly = true)
    @PreAuthorize(LEITURA)
    public Pagina<RelatorioGerado> versoes(UUID partidaId, PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        partidas.porId(clubeId, partidaId).orElseThrow(() -> new RecursoNaoEncontradoException("partida"));
        return relatorios.daPartida(clubeId, partidaId, pedido);
    }

    @Transactional(readOnly = true)
    @PreAuthorize(LEITURA)
    public RelatorioGerado porId(UUID id) {
        return relatorios
                .porId(contexto.clubeAtual(), id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("relatório"));
    }

    /**
     * De onde vêm as afirmações de uma versão (T028): os fatos, as partidas e os atletas do clube citados
     * pelos itens. Fato traz o selo de hoje (pode ter mudado depois da versão) e a URL pública.
     */
    public record FontesDoRelatorio(
            List<FatoVerificado> fatos,
            List<Partida> partidas,
            Map<UUID, String> nomesDosTimes,
            List<Atleta> atletas) {}

    @Transactional(readOnly = true)
    @PreAuthorize(LEITURA)
    public FontesDoRelatorio fontes(UUID id) {
        UUID clubeId = contexto.clubeAtual();
        RelatorioGerado g = porId(id);
        List<Origem> origens = g.relatorio().itens().stream()
                .flatMap(i -> i.origens().stream())
                .distinct()
                .toList();
        List<Partida> citadas = partidas.porIds(clubeId, ids(origens, Origem.Tipo.PARTIDA));
        Set<UUID> doTimes = new HashSet<>();
        citadas.forEach(p -> {
            doTimes.add(p.mandanteId());
            doTimes.add(p.visitanteId());
        });
        Map<UUID, String> nomes = times.porIds(doTimes).stream().collect(Collectors.toMap(Time::id, Time::nome));
        return new FontesDoRelatorio(
                fatos.porIds(clubeId, ids(origens, Origem.Tipo.FATO)),
                citadas,
                nomes,
                atletas.porIds(clubeId, ids(origens, Origem.Tipo.ATLETA)));
    }

    /** Uma versão diante de outra (por padrão, a anterior da mesma partida): o que mudou (T028). */
    public record Comparacao(
            RelatorioGerado atual, Optional<RelatorioGerado> anterior, List<MudancasNoRelatorio.Mudanca> mudancas) {}

    /** @throws IllegalArgumentException se as duas versões não são da mesma partida */
    @Transactional(readOnly = true)
    @PreAuthorize(LEITURA)
    public Comparacao comparar(UUID id, Optional<UUID> comId) {
        UUID clubeId = contexto.clubeAtual();
        RelatorioGerado atual = porId(id);
        Optional<RelatorioGerado> anterior = comId.isPresent()
                ? Optional.of(porId(comId.get()))
                : relatorios.anterior(clubeId, atual.relatorio().partidaId(), atual.versao());
        anterior.ifPresent(a -> {
            if (!a.relatorio().partidaId().equals(atual.relatorio().partidaId())) {
                throw new IllegalArgumentException("as duas versões precisam ser do relatório da mesma partida");
            }
        });
        return new Comparacao(
                atual,
                anterior,
                anterior.map(a -> MudancasNoRelatorio.comparar(a.relatorio(), atual.relatorio()))
                        .orElse(List.of()));
    }

    private record Preparo(PlanoDoRelatorio plano, PedidoDeRelatorio pedido) {}

    private Preparo preparar(UUID clubeId, UUID partidaId, UUID geradoPor) {
        DossieGerado dossie = dossies.gerarSemChecarPerfil(partidaId, geradoPor);
        DossieDoAdversario d = dossie.dossie();
        var cartoes = escalacoes.cartoesSemChecarPerfil(partidaId);
        List<Origem> origens = new ArrayList<>();
        origens.addAll(cartoes.origens());
        origens.addAll(d.forma().origens());
        origens.addAll(d.geral().origens());
        origens.addAll(d.formacoes().origens());
        origens.addAll(d.maisUtilizados().origens());
        d.jogadores().forEach(j -> origens.addAll(j.status().origens()));
        origens.addAll(d.bolaParada().penaltis().origens());

        Map<UUID, FatoVerificado> citados = fatos.porIds(clubeId, ids(origens, Origem.Tipo.FATO)).stream()
                .collect(Collectors.toMap(FatoVerificado::id, Function.identity()));
        Map<UUID, SeloDoRelatorio> seloDosFatos = new HashMap<>();
        citados.values().forEach(f -> seloDosFatos.put(f.id(), SeloDoRelatorio.de(f.confianca(), f.situacao())));

        List<Atleta> ativos = atletas.buscar(
                clubeId, new FiltroDeAtletas(Optional.empty(), Optional.empty(), Optional.empty(), true));
        Map<UUID, SituacaoNoElenco> situacoes = situacoes(ativos);
        var entrada = new MontagemDoRelatorio.Entrada(
                dossie,
                seloDosFatos,
                cruzamentos.seloDasPartidas(clubeId, ids(d.geral().origens(), Origem.Tipo.PARTIDA)),
                d.formacoes().origens().stream()
                        .map(o -> citados.get(o.id()))
                        .filter(f -> f != null && DE_ESCALACAO.contains(f.tipo()))
                        .limit(ESCALACOES_NO_RELATORIO)
                        .map(f -> new FatoDeEscalacao(f.id(), f.descricao()))
                        .toList(),
                elenco(situacoes, ativos),
                cartoes,
                cruzamentos.calcular(clubeId, d, ativos, situacoes));
        PlanoDoRelatorio plano = montagem.montar(entrada);
        return new Preparo(plano, pedido(clubeId, plano));
    }

    /** Situação dos atletas que não estão aptos ou estão pendurados. Só o status, nunca o detalhe clínico. */
    private Map<UUID, SituacaoNoElenco> situacoes(List<Atleta> ativos) {
        Map<UUID, SituacaoNoElenco> situacoes = new HashMap<>();
        status.statusDe(ativos).forEach((atleta, s) -> {
            SituacaoNoElenco situacao = switch (s) {
                case APTO -> null;
                case LESIONADO -> SituacaoNoElenco.LESIONADO;
                case EM_RETORNO -> SituacaoNoElenco.EM_RETORNO;
                case SUSPENSO -> SituacaoNoElenco.SUSPENSO;
                case PENDURADO -> SituacaoNoElenco.PENDURADO;
            };
            if (situacao != null) {
                situacoes.put(atleta, situacao);
            }
        });
        return situacoes;
    }

    private static List<AtletaDoClube> elenco(Map<UUID, SituacaoNoElenco> situacoes, List<Atleta> ativos) {
        return ativos.stream()
                .filter(a -> situacoes.containsKey(a.id()))
                .map(a -> new AtletaDoClube(a.id(), a.nome(), situacoes.get(a.id())))
                .toList();
    }

    private PedidoDeRelatorio pedido(UUID clubeId, PlanoDoRelatorio plano) {
        DossieDoAdversario d = plano.dossie().dossie();
        Partida partida = partidas.porId(clubeId, d.partidaId()).orElseThrow();
        Map<UUID, String> nomes = times.porIds(List.of(partida.mandanteId(), partida.visitanteId())).stream()
                .collect(Collectors.toMap(Time::id, Time::nome));
        String descricao = nomes.getOrDefault(partida.mandanteId(), "?") + " x "
                + nomes.getOrDefault(partida.visitanteId(), "?") + " · " + QUANDO.format(partida.dataHora());
        return new PedidoDeRelatorio(
                d.adversarioNome(),
                descricao,
                plano.paraRedigir().stream()
                        .map(s -> new PedidoDeRelatorio.SecaoDoPedido(
                                s.secao().name(),
                                s.secao().titulo(),
                                s.itens().stream()
                                        .map(i -> new PedidoDeRelatorio.ItemDoDossie(
                                                i.id(),
                                                i.descricao(),
                                                i.selo().name(),
                                                i.tipo() == null
                                                        ? null
                                                        : i.tipo().name()))
                                        .toList()))
                        .toList());
    }

    private static List<UUID> ids(List<Origem> origens, Origem.Tipo tipo) {
        return origens.stream()
                .filter(o -> o.tipo() == tipo)
                .map(Origem::id)
                .distinct()
                .toList();
    }
}
