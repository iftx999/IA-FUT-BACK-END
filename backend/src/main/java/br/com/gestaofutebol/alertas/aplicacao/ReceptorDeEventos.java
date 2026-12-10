package br.com.gestaofutebol.alertas.aplicacao;

import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavelAlterada;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPendente;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPublicado;
import br.com.gestaofutebol.alertas.dominio.Fato;
import br.com.gestaofutebol.alertas.dominio.GatilhoDeFadiga;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.TabelaDivergente;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.EventosProcessados;
import br.com.gestaofutebol.disciplina.dominio.SituacaoDisciplinarAlterada;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.fadiga.dominio.FadigaAlterada;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import br.com.gestaofutebol.ingestao.aplicacao.SituacaoDasFontes;
import br.com.gestaofutebol.ingestao.dominio.ColetaFalhou;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import br.com.gestaofutebol.medico.dominio.LesaoAlterada;
import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import br.com.gestaofutebol.verificacao.dominio.FatosEmConflito;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Entrada do motor de alertas pela fila (ADR 0010; substitui o ouvinte síncrono da ADR 0007).
 * Traduz cada evento em {@link Fato}s e chama {@link AlertaServico#registrar} no contexto do clube do
 * evento, numa transação só. Idempotente: o evento já processado é pulado, e a chave de cada fato
 * impede o mesmo alerta duas vezes para o mesmo usuário.
 */
@Service
public class ReceptorDeEventos {

    static final String CONSUMIDOR = "alertas";

    private final AlertaServico alertas;
    private final Atletas atletas;
    private final Competicoes competicoes;
    private final SituacaoDasFontes fontes;
    private final EventosProcessados processados;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final GatilhoDeFadiga gatilhoDeFadiga;
    private final int falhasParaAlertar;

    public ReceptorDeEventos(
            AlertaServico alertas,
            Atletas atletas,
            Competicoes competicoes,
            SituacaoDasFontes fontes,
            EventosProcessados processados,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes,
            @Value("${gf.alertas.fadiga.nivel-minimo:ALTA}") NivelDeFadiga nivelMinimoDeFadiga,
            @Value("${gf.alertas.coleta.falhas-seguidas:1}") int falhasParaAlertar) {
        this.alertas = alertas;
        this.atletas = atletas;
        this.competicoes = competicoes;
        this.fontes = fontes;
        this.processados = processados;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.gatilhoDeFadiga = new GatilhoDeFadiga(nivelMinimoDeFadiga);
        if (falhasParaAlertar < 1) {
            throw new IllegalArgumentException("gf.alertas.coleta.falhas-seguidas precisa ser ao menos 1");
        }
        this.falhasParaAlertar = falhasParaAlertar;
    }

    /** @return notificações geradas (0 também para evento repetido) */
    public int receber(UUID eventoId, SituacaoDisciplinarAlterada e) {
        return processar(eventoId, e.clubeId(), () -> {
            String atleta = nomeDoAtleta(e.clubeId(), e.atletaId());
            String competicao = competicoes
                    .porId(e.clubeId(), e.competicaoId())
                    .map(Competicao::nome)
                    .orElse("na competição");
            return switch (e.atual()) {
                case PENDURADO ->
                    List.of(new Fato.AtletaPendurado(e.clubeId(), e.atletaId(), atleta, competicao, e.cartaoId()));
                case SUSPENSO ->
                    List.of(new Fato.SuspensaoConfirmada(
                            e.clubeId(), e.atletaId(), atleta, competicao, e.jogosDeSuspensao(), e.cartaoId()));
                case REGULAR -> List.of();
            };
        });
    }

    public int receber(UUID eventoId, LesaoAlterada e) {
        return processar(eventoId, e.clubeId(), () -> {
            String atleta = nomeDoAtleta(e.clubeId(), e.atletaId());
            if (e.nova()) {
                return List.of(
                        new Fato.LesaoRegistrada(e.clubeId(), e.atletaId(), atleta, e.previsaoRetorno(), e.lesaoId()));
            }
            if (e.situacao() == SituacaoLesao.ATIVA) {
                return List.of();
            }
            return List.of(new Fato.RetornoDeLesao(
                    e.clubeId(),
                    e.atletaId(),
                    atleta,
                    e.situacao() == SituacaoLesao.LIBERADA,
                    e.previsaoRetorno(),
                    e.lesaoId()));
        });
    }

    public int receber(UUID eventoId, FadigaAlterada e) {
        return processar(eventoId, e.clubeId(), () -> {
            if (!gatilhoDeFadiga.dispara(e.anterior(), e.atual())) {
                return List.of();
            }
            return List.of(new Fato.FadigaElevada(
                    e.clubeId(),
                    e.atletaId(),
                    nomeDoAtleta(e.clubeId(), e.atletaId()),
                    e.atual() == NivelDeFadiga.ALTA,
                    e.motivos(),
                    e.mudancaId()));
        });
    }

    public int receber(ColetaFalhou e) {
        return processar(
                e.eventoId(),
                e.clubeId(),
                () -> fontes.falhaEmCurso(e.clubeId(), e.fonteId())
                        .filter(f -> f.falhas() >= falhasParaAlertar)
                        .<List<Fato>>map(f -> List.of(new Fato.FalhaDeColeta(
                                e.clubeId(), e.fonteId(), f.fonte(), f.falhas(), f.ultimoErro(), f.primeiraFalha())))
                        .orElse(List.of()));
    }

    public int receber(UUID eventoId, FatosEmConflito e) {
        return processar(
                eventoId,
                e.clubeId(),
                () -> List.of(new Fato.FatosEmConflito(e.clubeId(), e.assunto(), e.dado(), e.valores())));
    }

    public int receber(UUID eventoId, TabelaDivergente e) {
        return processar(
                eventoId,
                e.clubeId(),
                () -> List.of(new Fato.TabelaDivergente(
                        e.clubeId(), e.competicaoId(), e.competicao(), e.fonte(), e.diferencas(), e.chave())));
    }

    public int receber(UUID eventoId, RelatorioAutomaticoPublicado e) {
        return processar(
                eventoId,
                e.clubeId(),
                () -> List.of(
                        e.inicial()
                                ? new Fato.RelatorioPronto(
                                        e.clubeId(),
                                        e.relatorioId(),
                                        e.partidaId(),
                                        e.adversario(),
                                        e.partida(),
                                        e.resumo())
                                : new Fato.RelatorioAtualizado(
                                        e.clubeId(),
                                        e.relatorioId(),
                                        e.partidaId(),
                                        e.adversario(),
                                        e.partida(),
                                        e.versao(),
                                        e.mudancas())));
    }

    public int receber(UUID eventoId, RelatorioAutomaticoPendente e) {
        return processar(
                eventoId,
                e.clubeId(),
                () -> List.of(new Fato.PendenciaNoRelatorioAutomatico(
                        e.clubeId(), e.cicloId(), e.motivo(), e.titulo(), e.mensagem())));
    }

    public int receber(UUID eventoId, EscalacaoProvavelAlterada e) {
        return processar(
                eventoId,
                e.clubeId(),
                () -> List.of(new Fato.EscalacaoDoAdversarioMudou(
                        e.clubeId(),
                        e.partidaId(),
                        e.versao(),
                        e.adversario(),
                        e.partida(),
                        e.entraram(),
                        e.sairam(),
                        e.formacaoAntes(),
                        e.formacaoAgora())));
    }

    public int receber(ConflitoDeFontes e) {
        return receber(e.eventoId(), e);
    }

    public int receber(UUID eventoId, ConflitoDeFontes e) {
        return processar(
                eventoId,
                e.clubeId(),
                () -> List.of(new Fato.FontesEmConflito(
                        e.clubeId(),
                        e.partidaId(),
                        e.partida(),
                        e.dado(),
                        e.valores().stream()
                                .map(v -> v.fonte() + ": " + v.valor())
                                .toList())));
    }

    private int processar(UUID eventoId, UUID clubeId, Supplier<List<Fato>> traducao) {
        Integer geradas = contexto.executarComo(
                clubeId,
                () -> transacao.execute(s -> {
                    if (!processados.registrar(CONSUMIDOR, eventoId, clubeId)) {
                        return 0;
                    }
                    int total = 0;
                    for (Fato fato : traducao.get()) {
                        total += alertas.registrar(fato).size();
                    }
                    return total;
                }));
        return geradas == null ? 0 : geradas;
    }

    private String nomeDoAtleta(UUID clubeId, UUID atletaId) {
        return atletas.porId(clubeId, atletaId).map(Atleta::nome).orElse("Atleta");
    }
}
