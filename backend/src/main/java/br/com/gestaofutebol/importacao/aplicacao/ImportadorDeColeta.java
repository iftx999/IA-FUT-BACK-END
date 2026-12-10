package br.com.gestaofutebol.importacao.aplicacao;

import br.com.gestaofutebol.calendario.aplicacao.ConferenciaDaTabelaServico;
import br.com.gestaofutebol.calendario.aplicacao.DadosDaPartida;
import br.com.gestaofutebol.calendario.aplicacao.PartidaServico;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.disciplina.aplicacao.DisciplinaServico;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados;
import br.com.gestaofutebol.importacao.dominio.DadosInvalidosException;
import br.com.gestaofutebol.importacao.dominio.ImportacoesDeColeta;
import br.com.gestaofutebol.importacao.dominio.LeitorDeDados;
import br.com.gestaofutebol.importacao.dominio.NomeNaFonte;
import br.com.gestaofutebol.importacao.dominio.Reconciliador;
import br.com.gestaofutebol.importacao.dominio.ResultadoDaImportacao;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetaConcluida;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.ProcessadorDeColeta;
import br.com.gestaofutebol.verificacao.aplicacao.RegistroDeFatos;
import br.com.gestaofutebol.verificacao.dominio.EscalacaoEmTexto;
import br.com.gestaofutebol.verificacao.dominio.NovoFato;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Importa competição, partidas, placares e cartões de cada coleta concluída (T013), na transação e no
 * contexto do clube da coleta. Regras:
 *
 * <ul>
 *   <li>conteúdo ilegível não grava nada (resultado {@code INVALIDA});
 *   <li>partida cujo time ou competição não está ligado fica pendente até o analista resolver o nome;
 *   <li>cartão só do elenco do clube, e só se a disciplina o aceitaria (o resto conta como recusado);
 *   <li>reimportar não duplica: partida e cartão ficam ligados ao id da fonte; partida já lançada à mão
 *       (mesmo confronto) é reaproveitada;
 *   <li>cada resultado e cada cartão das partidas importadas (inclusive os do adversário) vira um fato
 *       verificado com fonte, coleta, data e confiança (T014);
 *   <li>resultado lançado à mão não é trocado em silêncio (T015): se a fonte traz resultado final
 *       igual, ele passa a valer como importado; diferente, a política {@code
 *       gf.importacao.resultado-manual} decide entre abrir um conflito de fontes e aplicar o da fonte;
 *   <li>classificação oficial que vem na coleta é conferida com a tabela calculada (T015).
 * </ul>
 */
@Component
public class ImportadorDeColeta implements ProcessadorDeColeta {

    private static final Logger LOG = LoggerFactory.getLogger(ImportadorDeColeta.class);
    /** Como o lançamento à mão aparece no conflito com a fonte. */
    static final String LANCAMENTO_MANUAL = "Lançamento manual";

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

    private final Map<String, LeitorDeDados> leitores = new HashMap<>();
    private final ColetasBrutas coletas;
    private final FontesDeDados fontes;
    private final Clubes clubes;
    private final Reconciliacao reconciliacao;
    private final CandidatosDoSistema candidatos;
    private final PartidaServico partidas;
    private final DisciplinaServico disciplina;
    private final ImportacoesDeColeta importacoes;
    private final RegistroDeFatos registroDeFatos;
    private final ConferenciaDaTabelaServico conferencia;
    private final PublicadorDeEventos eventos;
    private final PropriedadesDaImportacao.ResultadoManual politicaDoManual;
    private final Clock relogio;

    public ImportadorDeColeta(
            List<LeitorDeDados> leitores,
            ColetasBrutas coletas,
            FontesDeDados fontes,
            Clubes clubes,
            Reconciliacao reconciliacao,
            CandidatosDoSistema candidatos,
            PartidaServico partidas,
            DisciplinaServico disciplina,
            ImportacoesDeColeta importacoes,
            RegistroDeFatos registroDeFatos,
            ConferenciaDaTabelaServico conferencia,
            PublicadorDeEventos eventos,
            PropriedadesDaImportacao propriedades,
            Clock relogio) {
        for (LeitorDeDados leitor : leitores) {
            for (String conector : leitor.conectores()) {
                if (this.leitores.putIfAbsent(conector, leitor) != null) {
                    throw new IllegalStateException("dois leitores para o conector " + conector);
                }
            }
        }
        this.coletas = coletas;
        this.fontes = fontes;
        this.clubes = clubes;
        this.reconciliacao = reconciliacao;
        this.candidatos = candidatos;
        this.partidas = partidas;
        this.disciplina = disciplina;
        this.importacoes = importacoes;
        this.registroDeFatos = registroDeFatos;
        this.conferencia = conferencia;
        this.eventos = eventos;
        this.politicaDoManual = propriedades.resultadoManual();
        this.relogio = relogio;
    }

    /** "2 x 1", "2 x 1 (em andamento)", "adiada" ou "agendada". */
    static String descrever(SituacaoPartida situacao, Placar placar) {
        return switch (situacao) {
            case ENCERRADA -> placar.golsMandante() + " x " + placar.golsVisitante();
            case EM_ANDAMENTO -> placar.golsMandante() + " x " + placar.golsVisitante() + " (em andamento)";
            case ADIADA -> "adiada";
            case AGENDADA -> "agendada";
        };
    }

    @Override
    public String nome() {
        return "importacao";
    }

    @Override
    public void processar(ColetaConcluida evento) {
        importar(evento.clubeId(), evento.coletaId(), evento.fonteId());
    }

    /**
     * Importa (ou reimporta) a coleta. Precisa de transação e do contexto do clube.
     *
     * @return vazio se a fonte não tem leitor (não é importada)
     */
    public Optional<ResultadoDaImportacao> importar(UUID clubeId, UUID coletaId, UUID fonteId) {
        Optional<FonteDados> fonte = fontes.porId(clubeId, fonteId);
        Optional<LeitorDeDados> leitor = fonte.map(FonteDados::conector).map(leitores::get);
        if (leitor.isEmpty()) {
            return Optional.empty();
        }
        Instant agora = Instant.now(relogio);
        byte[] conteudo = coletas.conteudo(clubeId, coletaId)
                .orElseThrow(() -> new IllegalStateException("coleta sem conteúdo: " + coletaId));
        DadosImportados dados;
        try {
            dados = leitor.get().ler(conteudo);
        } catch (DadosInvalidosException e) {
            LOG.warn("Coleta {} da fonte {} não pôde ser lida: {}", coletaId, fonteId, e.getMessage());
            var invalida = new ResultadoDaImportacao(
                    coletaId,
                    clubeId,
                    fonteId,
                    ResultadoDaImportacao.Situacao.INVALIDA,
                    0,
                    0,
                    0,
                    0,
                    0,
                    e.getMessage(),
                    agora);
            importacoes.salvar(invalida);
            return Optional.of(invalida);
        }
        var execucao =
                new Execucao(clubeId, fonte.get(), agora, dados.competicao().temporada());
        ResultadoDaImportacao resultado = execucao.importar(coletaId, dados);
        ColetaBruta coleta = coletas.porId(clubeId, coletaId)
                .orElseThrow(() -> new IllegalStateException("coleta não encontrada: " + coletaId));
        registroDeFatos.registrar(fonte.get(), coleta, execucao.fatos, agora);
        importacoes.salvar(resultado);
        return Optional.of(resultado);
    }

    /** Uma importação: guarda os candidatos já carregados e as contagens. */
    private final class Execucao {

        private final UUID clubeId;
        private final UUID fonteId;
        private final FonteDados fonte;
        private final Instant agora;
        private final int temporada;
        private final Map<TipoDeEntidade, List<Reconciliador.Candidato>> cache = new EnumMap<>(TipoDeEntidade.class);
        private final UUID timeDoClube;
        private final List<NovoFato> fatos = new ArrayList<>();
        private int partidasImportadas;
        private int partidasPendentes;
        private int cartoesImportados;
        private int cartoesPendentes;
        private int cartoesRecusados;
        private int timesDaTabelaPendentes;

        Execucao(UUID clubeId, FonteDados fonte, Instant agora, int temporada) {
            this.clubeId = clubeId;
            this.fonteId = fonte.id();
            this.fonte = fonte;
            this.agora = agora;
            this.temporada = temporada;
            this.timeDoClube = clubes.porId(clubeId).map(Clube::timeId).orElseThrow();
        }

        ResultadoDaImportacao importar(UUID coletaId, DadosImportados dados) {
            Optional<UUID> competicao = ligar(
                    TipoDeEntidade.COMPETICAO,
                    dados.competicao().id(),
                    dados.competicao().nome() + " " + dados.competicao().temporada());
            for (DadosImportados.Partida p : dados.partidas()) {
                Optional<UUID> mandante = ligar(
                        TipoDeEntidade.TIME, p.mandante().id(), p.mandante().nome());
                Optional<UUID> visitante = ligar(
                        TipoDeEntidade.TIME, p.visitante().id(), p.visitante().nome());
                if (competicao.isEmpty() || mandante.isEmpty() || visitante.isEmpty()) {
                    partidasPendentes++;
                    continue;
                }
                UUID partida = gravarPartida(competicao.get(), p, mandante.get(), visitante.get());
                partidasImportadas++;
                importarCartoes(partida, p, mandante.get(), visitante.get());
                anotarFatos(dados.competicao(), p, partida, mandante.get(), visitante.get());
            }
            if (competicao.isPresent() && !dados.classificacao().isEmpty()) {
                conferirTabela(competicao.get(), coletaId, dados.classificacao());
            }
            boolean completa = partidasPendentes == 0 && cartoesPendentes == 0 && timesDaTabelaPendentes == 0;
            return new ResultadoDaImportacao(
                    coletaId,
                    clubeId,
                    fonteId,
                    completa ? ResultadoDaImportacao.Situacao.COMPLETA : ResultadoDaImportacao.Situacao.COM_PENDENCIAS,
                    partidasImportadas,
                    partidasPendentes,
                    cartoesImportados,
                    cartoesPendentes,
                    cartoesRecusados,
                    null,
                    agora);
        }

        private Optional<UUID> ligar(TipoDeEntidade tipo, String idExterno, String nome) {
            return reconciliacao.ligar(
                    clubeId,
                    fonteId,
                    tipo,
                    idExterno,
                    nome,
                    () -> cache.computeIfAbsent(tipo, t -> candidatos.de(t, clubeId, OptionalInt.of(temporada))),
                    agora);
        }

        private UUID gravarPartida(UUID competicao, DadosImportados.Partida p, UUID mandante, UUID visitante) {
            var dados = new DadosDaPartida(competicao, p.rodada(), null, p.dataHora(), mandante, visitante);
            Optional<Partida> existente = reconciliacao
                    .jaImportado(clubeId, fonteId, TipoDeEntidade.PARTIDA, p.id())
                    .flatMap(id -> partidas.porIds(List.of(id)).stream().findFirst())
                    .map(d -> d.partida())
                    .or(() -> partidas.doConfronto(competicao, p.rodada(), mandante, visitante));
            Partida partida;
            if (existente.isEmpty()) {
                partida = partidas.lancar(dados).partida();
            } else {
                partida = existente.get();
                boolean mudou = !partida.dataHora().equals(p.dataHora())
                        || partidas.numeroDaRodada(partida) != p.rodada()
                        || !partida.competicaoId().equals(competicao);
                if (mudou && partida.competicaoId().equals(competicao)) {
                    partida = partidas.atualizar(partida.id(), dados).partida();
                }
            }
            partida = registrarResultado(partida, p);
            if (existente.isEmpty()
                    || reconciliacao
                            .jaImportado(clubeId, fonteId, TipoDeEntidade.PARTIDA, p.id())
                            .isEmpty()) {
                reconciliacao.registrarImportado(
                        clubeId,
                        fonteId,
                        TipoDeEntidade.PARTIDA,
                        p.id(),
                        p.mandante().nome() + " x " + p.visitante().nome(),
                        partida.id(),
                        agora);
            }
            return partida.id();
        }

        /**
         * Resultado importado. Lançamento manual só muda diante de resultado final da fonte (encerrada ou
         * adiada): igual, passa a valer como importado; diferente, segue a política configurada.
         */
        private Partida registrarResultado(Partida partida, DadosImportados.Partida p) {
            SituacaoPartida situacao = SituacaoPartida.valueOf(p.situacao().name());
            Placar placar = p.placar() == null
                    ? null
                    : new Placar(p.placar().mandante(), p.placar().visitante());
            boolean igual = partida.situacao() == situacao && Objects.equals(partida.placar(), placar);
            if (!partida.resultadoManual()) {
                return igual
                        ? partida
                        : partidas.registrarResultadoImportado(partida.id(), situacao, placar)
                                .partida();
            }
            boolean finalDaFonte = situacao == SituacaoPartida.ENCERRADA || situacao == SituacaoPartida.ADIADA;
            if (!finalDaFonte) {
                return partida;
            }
            if (igual || politicaDoManual == PropriedadesDaImportacao.ResultadoManual.SOBRESCREVER) {
                return partidas.registrarResultadoImportado(partida.id(), situacao, placar)
                        .partida();
            }
            eventos.publicar(new ConflitoDeFontes(
                    UUID.randomUUID(),
                    clubeId,
                    partida.id(),
                    p.mandante().nome() + " x " + p.visitante().nome() + ", "
                            + DIA.format(partida.dataHora().atZone(Calendario.FUSO)),
                    "resultado",
                    List.of(
                            new ConflitoDeFontes.Valor(
                                    LANCAMENTO_MANUAL, descrever(partida.situacao(), partida.placar())),
                            new ConflitoDeFontes.Valor(fonte.nome(), descrever(situacao, placar))),
                    agora));
            return partida;
        }

        /** Liga os times da classificação oficial e confere com a calculada; time sem ligação adia a conferência. */
        private void conferirTabela(UUID competicao, UUID coletaId, List<DadosImportados.LinhaDaClassificacao> tabela) {
            List<ConferenciaDaTabelaServico.LinhaOficial> oficial = new ArrayList<>();
            for (DadosImportados.LinhaDaClassificacao l : tabela) {
                Optional<UUID> time =
                        ligar(TipoDeEntidade.TIME, l.time().id(), l.time().nome());
                if (time.isEmpty()) {
                    timesDaTabelaPendentes++;
                    continue;
                }
                oficial.add(
                        new ConferenciaDaTabelaServico.LinhaOficial(time.get(), l.posicao(), l.pontos(), l.jogos()));
            }
            if (timesDaTabelaPendentes == 0) {
                conferencia.conferir(competicao, fonteId, fonte.nome(), coletaId, oficial);
            }
        }

        /** Resultado (se a partida já tem placar) e todos os cartões, do clube e do adversário. */
        private void anotarFatos(
                DadosImportados.Competicao competicao,
                DadosImportados.Partida p,
                UUID partida,
                UUID mandante,
                UUID visitante) {
            if (p.placar() != null) {
                var valor = new LinkedHashMap<String, String>();
                valor.put("competicao", competicao.nome() + " " + competicao.temporada());
                valor.put("rodada", String.valueOf(p.rodada()));
                valor.put("dataHora", p.dataHora().toString());
                valor.put("situacao", p.situacao().name());
                valor.put("mandante", p.mandante().nome());
                valor.put("visitante", p.visitante().nome());
                valor.put("golsMandante", String.valueOf(p.placar().mandante()));
                valor.put("golsVisitante", String.valueOf(p.placar().visitante()));
                String descricao = p.mandante().nome() + " " + p.placar().mandante() + " x "
                        + p.placar().visitante() + " " + p.visitante().nome()
                        + (p.situacao() == DadosImportados.Situacao.EM_ANDAMENTO ? " (em andamento)" : "");
                fatos.add(new NovoFato(
                        TipoDeFato.RESULTADO,
                        p.id(),
                        valor,
                        descricao,
                        partida,
                        partida,
                        List.of(mandante, visitante)));
            }
            boolean jogaOClube = timeDoClube.equals(mandante) || timeDoClube.equals(visitante);
            for (DadosImportados.Cartao c : DadosImportados.cartoesDe(p)) {
                boolean doMandante = c.time().equals(p.mandante().id());
                UUID time = doMandante ? mandante : visitante;
                String nomeDoTime =
                        doMandante ? p.mandante().nome() : p.visitante().nome();
                UUID cartao = jogaOClube && timeDoClube.equals(time)
                        ? reconciliacao
                                .jaImportado(clubeId, fonteId, TipoDeEntidade.CARTAO, c.id())
                                .orElse(null)
                        : null;
                var valor = new LinkedHashMap<String, String>();
                valor.put("atleta", c.atleta().nome());
                valor.put("time", nomeDoTime);
                valor.put("tipo", c.tipo().name());
                valor.put("minuto", c.minuto() == null ? null : String.valueOf(c.minuto()));
                valor.put("partida", p.mandante().nome() + " x " + p.visitante().nome());
                String descricao = (c.tipo() == DadosImportados.TipoDeCartao.AMARELO ? "Amarelo" : "Vermelho")
                        + " para " + c.atleta().nome() + " (" + nomeDoTime + ")"
                        + (c.minuto() == null ? "" : " aos " + c.minuto() + "'")
                        + ", " + p.mandante().nome() + " x " + p.visitante().nome();
                fatos.add(new NovoFato(TipoDeFato.CARTAO, c.id(), valor, descricao, partida, cartao, List.of(time)));
            }
            for (DadosImportados.Penalti c : DadosImportados.penaltisDe(p)) {
                boolean doMandante = c.time().equals(p.mandante().id());
                UUID time = doMandante ? mandante : visitante;
                String nomeDoTime =
                        doMandante ? p.mandante().nome() : p.visitante().nome();
                var valor = new LinkedHashMap<String, String>();
                valor.put("atleta", c.atleta().nome());
                valor.put("time", nomeDoTime);
                valor.put("resultado", c.convertido() ? "CONVERTIDO" : "PERDIDO");
                valor.put("minuto", c.minuto() == null ? null : String.valueOf(c.minuto()));
                valor.put("partida", p.mandante().nome() + " x " + p.visitante().nome());
                String descricao = "Pênalti " + (c.convertido() ? "convertido" : "perdido") + " por "
                        + c.atleta().nome() + " (" + nomeDoTime + ")"
                        + (c.minuto() == null ? "" : " aos " + c.minuto() + "'")
                        + ", " + p.mandante().nome() + " x " + p.visitante().nome();
                fatos.add(new NovoFato(TipoDeFato.PENALTI, c.id(), valor, descricao, partida, null, List.of(time)));
            }
            for (DadosImportados.Escalacao e : DadosImportados.escalacoesDe(p)) {
                boolean doMandante = e.time().equals(p.mandante().id());
                String nomeDoTime =
                        doMandante ? p.mandante().nome() : p.visitante().nome();
                List<EscalacaoEmTexto.Titular> titulares = e.titulares().stream()
                        .map(t -> new EscalacaoEmTexto.Titular(
                                t.nome(),
                                t.posicao() == null ? null : t.posicao().name(),
                                t.linha(),
                                t.coluna()))
                        .toList();
                var valor = new LinkedHashMap<String, String>();
                valor.put("time", nomeDoTime);
                valor.put("partida", p.mandante().nome() + " x " + p.visitante().nome());
                valor.putAll(new EscalacaoEmTexto(e.formacao(), titulares, e.reservas()).paraValor());
                String descricao = "Escalação do " + nomeDoTime
                        + (e.formacao() == null ? "" : " (" + e.formacao() + ")") + " em "
                        + p.mandante().nome() + " x " + p.visitante().nome();
                fatos.add(new NovoFato(
                        TipoDeFato.ESCALACAO,
                        p.id() + "-escalacao-" + e.time(),
                        valor,
                        descricao,
                        partida,
                        null,
                        List.of(doMandante ? mandante : visitante)));
            }
        }

        private void importarCartoes(UUID partida, DadosImportados.Partida p, UUID mandante, UUID visitante) {
            if (!timeDoClube.equals(mandante) && !timeDoClube.equals(visitante)) {
                return;
            }
            String idDoClubeNaFonte = timeDoClube.equals(mandante)
                    ? p.mandante().id()
                    : p.visitante().id();
            for (DadosImportados.Cartao c : DadosImportados.cartoesDe(p)) {
                // Cartões do adversário entram com os fatos verificados (T014); aqui, só o elenco.
                if (!c.time().equals(idDoClubeNaFonte)
                        || reconciliacao
                                .jaImportado(clubeId, fonteId, TipoDeEntidade.CARTAO, c.id())
                                .isPresent()) {
                    continue;
                }
                String idDoAtleta = c.atleta().id() == null || c.atleta().id().isBlank()
                        ? "nome:" + NomeNaFonte.normalizar(c.atleta().nome(), TipoDeEntidade.ATLETA)
                        : c.atleta().id();
                Optional<UUID> atleta =
                        ligar(TipoDeEntidade.ATLETA, idDoAtleta, c.atleta().nome());
                if (atleta.isEmpty()) {
                    cartoesPendentes++;
                    continue;
                }
                TipoCartao tipo = TipoCartao.valueOf(c.tipo().name());
                if (!disciplina.aceitaCartao(partida, atleta.get(), tipo)) {
                    cartoesRecusados++;
                    continue;
                }
                UUID cartao = disciplina
                        .lancar(partida, atleta.get(), tipo, c.minuto())
                        .cartao()
                        .id();
                reconciliacao.registrarImportado(
                        clubeId,
                        fonteId,
                        TipoDeEntidade.CARTAO,
                        c.id(),
                        c.atleta().nome(),
                        cartao,
                        agora);
                cartoesImportados++;
            }
        }
    }
}
