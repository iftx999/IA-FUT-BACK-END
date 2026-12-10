package br.com.gestaofutebol.importacao.aplicacao;

import br.com.gestaofutebol.calendario.aplicacao.CompeticaoServico;
import br.com.gestaofutebol.calendario.aplicacao.DadosDaPartida;
import br.com.gestaofutebol.calendario.aplicacao.PartidaServico;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.CampeonatoNaFonte;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.EquipeNaFonte;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.JogoNaFonte;
import br.com.gestaofutebol.importacao.dominio.Equivalencia;
import br.com.gestaofutebol.importacao.dominio.Equivalencias;
import br.com.gestaofutebol.importacao.dominio.Reconciliador;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import br.com.gestaofutebol.ingestao.aplicacao.ColetaServico;
import br.com.gestaofutebol.ingestao.aplicacao.FonteDadosServico;
import br.com.gestaofutebol.ingestao.aplicacao.FonteDadosServico.DadosDaFonte;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Monta o clube a partir da fonte (T035): o gestor escolhe a equipe, a temporada e os campeonatos, e o
 * sistema cria competição, fonte e equivalências (como escolha do gestor, sem passar pela revisão) e lança
 * o jogo do clube mais próximo de hoje para disparar a primeira coleta, que traz a temporada inteira.
 */
@Service
@EnableConfigurationProperties(PropriedadesDoClubePelaFonte.class)
public class ClubePelaFonte {

    /** O que foi feito com cada campeonato escolhido. {@code aviso} explica o que ficou faltando. */
    public record CampeonatoVinculado(
            String campeonatoId,
            String nome,
            UUID competicaoId,
            UUID fonteId,
            UUID partidaInicialId,
            UUID coletaId,
            boolean novo,
            String aviso) {}

    /** Vínculo atual do clube com a fonte: a equipe e as competições ligadas. */
    public record Vinculo(String equipeId, String equipe, List<CompeticaoVinculada> competicoes) {}

    public record CompeticaoVinculada(UUID competicaoId, String nome, int temporada, UUID fonteId) {}

    private final CatalogoDaFonte catalogo;
    private final Competicoes competicoes;
    private final CompeticaoServico competicaoServico;
    private final PartidaServico partidas;
    private final FonteDadosServico fontes;
    private final ColetaServico coletas;
    private final Equivalencias equivalencias;
    private final CandidatosDoSistema candidatos;
    private final Reconciliador reconciliador;
    private final Clubes clubes;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final PropriedadesDoClubePelaFonte propriedades;
    private final Clock relogio;
    private final LigacoesDoGestor ligacoes;

    ClubePelaFonte(
            CatalogoDaFonte catalogo,
            Competicoes competicoes,
            CompeticaoServico competicaoServico,
            PartidaServico partidas,
            FonteDadosServico fontes,
            ColetaServico coletas,
            Equivalencias equivalencias,
            CandidatosDoSistema candidatos,
            PropriedadesDaImportacao importacao,
            Clubes clubes,
            ContextoDeClube contexto,
            TransactionTemplate transacao,
            PropriedadesDoClubePelaFonte propriedades,
            Clock relogio,
            LigacoesDoGestor ligacoes) {
        this.catalogo = catalogo;
        this.competicoes = competicoes;
        this.competicaoServico = competicaoServico;
        this.partidas = partidas;
        this.fontes = fontes;
        this.coletas = coletas;
        this.equivalencias = equivalencias;
        this.candidatos = candidatos;
        this.reconciliador = new Reconciliador(importacao.similaridadeMinima());
        this.clubes = clubes;
        this.contexto = contexto;
        this.transacao = transacao;
        this.propriedades = propriedades;
        this.relogio = relogio;
        this.ligacoes = ligacoes;
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'ANALISTA')")
    public List<EquipeNaFonte> buscarEquipes(String nome) {
        return catalogo.buscarEquipes(nome);
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'ANALISTA')")
    public List<CampeonatoNaFonte> campeonatos(String equipeId, int temporada) {
        return catalogo.campeonatos(equipeId, temporada);
    }

    /** Vínculo atual: equipe ligada ao time do clube nas fontes do catálogo, e as competições delas. */
    @PreAuthorize("hasAnyRole('GESTOR', 'ANALISTA')")
    public Optional<Vinculo> vinculo() {
        UUID clubeId = contexto.clubeAtual();
        return transacao.execute(s -> {
            UUID timeDoClube = timeDoClube(clubeId);
            String equipeId = null;
            String equipe = null;
            List<CompeticaoVinculada> ligadas = new ArrayList<>();
            for (FonteDados fonte : fontesDoCatalogo(clubeId)) {
                Optional<Equivalencia> time = equivalencias.ligadas(clubeId, fonte.id(), TipoDeEntidade.TIME).stream()
                        .filter(e -> timeDoClube.equals(e.entidadeId()))
                        .findFirst();
                if (time.isEmpty()) {
                    continue;
                }
                equipeId = time.get().idExterno();
                equipe = time.get().nomeNaFonte();
                equivalencias.ligadas(clubeId, fonte.id(), TipoDeEntidade.COMPETICAO).stream()
                        .map(e -> competicoes.porId(clubeId, e.entidadeId()))
                        .flatMap(Optional::stream)
                        .forEach(
                                c -> ligadas.add(new CompeticaoVinculada(c.id(), c.nome(), c.temporada(), fonte.id())));
            }
            ligadas.sort(Comparator.comparing(CompeticaoVinculada::temporada)
                    .reversed()
                    .thenComparing(CompeticaoVinculada::nome));
            return equipeId == null ? Optional.<Vinculo>empty() : Optional.of(new Vinculo(equipeId, equipe, ligadas));
        });
    }

    /**
     * Vincula os campeonatos escolhidos. Repetir não duplica: competição, fonte e equivalências são
     * reaproveitadas, e só fonte nova dispara a primeira coleta.
     */
    @PreAuthorize("hasRole('GESTOR')")
    public List<CampeonatoVinculado> vincular(
            UUID usuarioId, String equipeId, String nomeDaEquipe, int temporada, List<String> campeonatoIds) {
        if (campeonatoIds == null || campeonatoIds.isEmpty()) {
            throw new IllegalArgumentException("Escolha ao menos um campeonato.");
        }
        UUID clubeId = contexto.clubeAtual();
        List<CampeonatoNaFonte> daEquipe = catalogo.campeonatos(equipeId, temporada);
        List<CampeonatoVinculado> feitos = new ArrayList<>();
        for (String id : campeonatoIds.stream().distinct().toList()) {
            CampeonatoNaFonte campeonato = daEquipe.stream()
                    .filter(c -> c.id().equals(id))
                    .findFirst()
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Campeonato da equipe na temporada"));
            if (!campeonato.importavel()) {
                throw new ConflitoException(campeonato.nome() + ": " + campeonato.motivo());
            }
            feitos.add(vincularCampeonato(clubeId, usuarioId, equipeId, nomeDaEquipe, temporada, campeonato));
        }
        return feitos;
    }

    private CampeonatoVinculado vincularCampeonato(
            UUID clubeId,
            UUID usuarioId,
            String equipeId,
            String nomeDaEquipe,
            int temporada,
            CampeonatoNaFonte campeonato) {
        String url = catalogo.urlDaFonte(campeonato.id(), temporada);
        Optional<FonteDados> existente = fontesDoCatalogo(clubeId).stream()
                .filter(f -> url.equals(f.url()))
                .findFirst();
        FonteDados fonte = existente.orElseGet(() -> fontes.cadastrar(
                new DadosDaFonte(
                        nomeDaFonte(campeonato, temporada),
                        TipoDeFonte.API_ESPORTIVA,
                        url,
                        catalogo.conector(),
                        propriedades.pesoDeConfianca(),
                        ModoDeUso.ALIMENTA_RELATORIO,
                        true,
                        propriedades.antecedenciasMin().stream()
                                .map(Duration::ofMinutes)
                                .toList()),
                // O gestor escolheu a API contratada pelo clube: a escolha é a confirmação do direito.
                usuarioId,
                true));
        Competicao competicao = transacao.execute(s -> {
            Optional<UUID> ligada = equivalencias
                    .porChave(clubeId, fonte.id(), TipoDeEntidade.COMPETICAO, campeonato.id())
                    .filter(Equivalencia::ligada)
                    .map(Equivalencia::entidadeId);
            return ligada.flatMap(c -> competicoes.porId(clubeId, c))
                    .or(() -> competicoes.doClube(clubeId).stream()
                            .filter(c -> c.temporada() == temporada && c.nome().equalsIgnoreCase(campeonato.nome()))
                            .findFirst())
                    .orElse(null);
        });
        if (competicao == null) {
            competicao =
                    competicaoServico.cadastrar(campeonato.nome(), null, temporada, TipoCompeticao.PONTOS_CORRIDOS);
        }
        UUID competicaoId = competicao.id();
        UUID timeDoClube = transacao.execute(s -> {
            ligar(
                    clubeId,
                    fonte.id(),
                    TipoDeEntidade.COMPETICAO,
                    campeonato.id(),
                    campeonato.nome() + " " + temporada,
                    competicaoId,
                    usuarioId);
            ligar(clubeId, fonte.id(), TipoDeEntidade.TIME, equipeId, nomeDaEquipe, timeDoClube(clubeId), usuarioId);
            return timeDoClube(clubeId);
        });
        if (existente.isPresent()) {
            return new CampeonatoVinculado(
                    campeonato.id(),
                    campeonato.nome(),
                    competicaoId,
                    fonte.id(),
                    null,
                    null,
                    false,
                    "Já vinculado: as coletas seguem pelos horários da fonte.");
        }
        Optional<UUID> inicial =
                jogoInicial(clubeId, usuarioId, fonte.id(), competicaoId, campeonato, temporada, equipeId, timeDoClube);
        if (inicial.isEmpty()) {
            return new CampeonatoVinculado(
                    campeonato.id(),
                    campeonato.nome(),
                    competicaoId,
                    fonte.id(),
                    null,
                    null,
                    true,
                    "Nenhum jogo do clube com adversário reconhecido no cadastro: a primeira coleta acontece quando"
                            + " houver um jogo do clube nesta competição.");
        }
        UUID coleta = coletas.coletarAgora(clubeId, fonte.id(), inicial.get()).id();
        return new CampeonatoVinculado(
                campeonato.id(), campeonato.nome(), competicaoId, fonte.id(), inicial.get(), coleta, true, null);
    }

    /**
     * O jogo do clube mais próximo de hoje cujo adversário tem nome idêntico (e único) no cadastro. Lançado
     * no calendário e ligado ao id da fonte, para a importação reconhecê-lo em vez de duplicar.
     */
    private Optional<UUID> jogoInicial(
            UUID clubeId,
            UUID usuarioId,
            UUID fonteId,
            UUID competicaoId,
            CampeonatoNaFonte campeonato,
            int temporada,
            String equipeId,
            UUID timeDoClube) {
        Instant agora = Instant.now(relogio);
        List<JogoNaFonte> jogos = new ArrayList<>(catalogo.jogosDaEquipe(campeonato.id(), temporada, equipeId));
        jogos.sort(
                Comparator.comparing(j -> Duration.between(agora, j.dataHora()).abs()));
        var times = transacao.execute(s -> candidatos.de(TipoDeEntidade.TIME, clubeId, OptionalInt.empty()));
        for (JogoNaFonte jogo : jogos) {
            boolean emCasa = jogo.mandante().id().equals(equipeId);
            EquipeNaFonte rival = emCasa ? jogo.visitante() : jogo.mandante();
            Optional<UUID> adversario = reconciliador
                    .reconciliar(rival.nome(), TipoDeEntidade.TIME, times)
                    .ligado();
            if (adversario.isEmpty() || adversario.get().equals(timeDoClube)) {
                continue;
            }
            UUID mandante = emCasa ? timeDoClube : adversario.get();
            UUID visitante = emCasa ? adversario.get() : timeDoClube;
            UUID partida = transacao.execute(s -> partidas.doConfronto(competicaoId, jogo.rodada(), mandante, visitante)
                    .map(p -> p.id())
                    .orElseGet(() -> partidas.lancar(new DadosDaPartida(
                                    competicaoId, jogo.rodada(), null, jogo.dataHora(), mandante, visitante))
                            .partida()
                            .id()));
            transacao.executeWithoutResult(s -> {
                ligar(clubeId, fonteId, TipoDeEntidade.TIME, rival.id(), rival.nome(), adversario.get(), usuarioId);
                ligar(
                        clubeId,
                        fonteId,
                        TipoDeEntidade.PARTIDA,
                        jogo.id(),
                        jogo.mandante().nome() + " x " + jogo.visitante().nome(),
                        partida,
                        usuarioId);
            });
            return Optional.of(partida);
        }
        return Optional.empty();
    }

    private void ligar(
            UUID clubeId,
            UUID fonteId,
            TipoDeEntidade tipo,
            String idExterno,
            String nome,
            UUID entidade,
            UUID usuarioId) {
        ligacoes.ligar(clubeId, fonteId, tipo, idExterno, nome, entidade, usuarioId);
    }

    /** Fontes do clube que coletam pelo conector do catálogo (a API-Football). */
    private List<FonteDados> fontesDoCatalogo(UUID clubeId) {
        return fontes.listar().stream()
                .filter(f -> f.clubeId().equals(clubeId) && catalogo.conector().equals(f.conector()))
                .toList();
    }

    private UUID timeDoClube(UUID clubeId) {
        return clubes.porId(clubeId).map(Clube::timeId).orElseThrow(() -> new RecursoNaoEncontradoException("Clube"));
    }

    private static String nomeDaFonte(CampeonatoNaFonte campeonato, int temporada) {
        String nome = "API-Football · " + campeonato.nome() + " " + temporada;
        return nome.length() > 120 ? nome.substring(0, 120) : nome;
    }
}
