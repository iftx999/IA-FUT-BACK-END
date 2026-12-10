package br.com.gestaofutebol.verificacao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.ingestao.dominio.FonteAlterada;
import br.com.gestaofutebol.verificacao.dominio.DescricaoDoAssunto;
import br.com.gestaofutebol.verificacao.dominio.EventoDoHistorico;
import br.com.gestaofutebol.verificacao.dominio.FatoParaVerificar;
import br.com.gestaofutebol.verificacao.dominio.FatosEmConflito;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados;
import br.com.gestaofutebol.verificacao.dominio.HistoricoDoFato;
import br.com.gestaofutebol.verificacao.dominio.SituacaoDoFato;
import br.com.gestaofutebol.verificacao.dominio.VerificacaoCruzada;
import br.com.gestaofutebol.verificacao.dominio.VerificacaoCruzada.Avaliacao;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Aplica a {@link VerificacaoCruzada} aos assuntos tocados por uma coleta ou por uma mudança de fonte,
 * grava o que mudou no histórico do fato e publica {@link FatosEmConflito} quando um assunto entra em
 * conflito. Roda na transação e no contexto do clube de quem chamou.
 */
@Component
@EnableConfigurationProperties(PropriedadesDaVerificacao.class)
public class VerificacaoDeFatos {

    private final FatosVerificados fatos;
    private final VerificacaoCruzada regra;
    private final PublicadorDeEventos eventos;
    private final Clock relogio;

    public VerificacaoDeFatos(
            FatosVerificados fatos,
            PropriedadesDaVerificacao propriedades,
            PublicadorDeEventos eventos,
            Clock relogio) {
        this.fatos = fatos;
        this.regra = new VerificacaoCruzada(propriedades.janela(), propriedades.pesoMinimo());
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** Reavalia os assuntos destes fatos e os assuntos que eles deixaram. */
    public void reavaliar(
            UUID clubeId, Collection<UUID> fatosTocados, Collection<String> outrosAssuntos, Instant agora) {
        Set<String> assuntos = new LinkedHashSet<>(fatos.assuntosDe(clubeId, fatosTocados));
        outrosAssuntos.stream().filter(Objects::nonNull).forEach(assuntos::add);
        assuntos.forEach(a -> reavaliarAssunto(clubeId, a, agora));
    }

    /**
     * Fonte desativada: os fatos dela ficam, marcados para reavaliação, e deixam de confirmar ou contestar
     * os outros. Reativada: a marca sai. Peso mudado: os assuntos dela são recalculados.
     */
    @EventListener
    public void aoAlterarFonte(FonteAlterada e) {
        Instant agora = Instant.now(relogio);
        if (e.ativacaoMudou()) {
            String detalhe = e.ativa()
                    ? "Fonte reativada: o fato volta a contar na verificação"
                    : "Fonte desativada: o fato fica, mas precisa ser reavaliado";
            for (UUID id : fatos.marcarReavaliacao(e.clubeId(), e.fonteId(), !e.ativa())) {
                fatos.porId(e.clubeId(), id)
                        .ifPresent(f -> fatos.registrarHistorico(
                                e.clubeId(),
                                new HistoricoDoFato(
                                        id, agora, EventoDoHistorico.FONTE, f.confianca(), f.situacao(), detalhe)));
            }
        }
        if (e.ativacaoMudou() || e.pesoMudou()) {
            fatos.assuntosDaFonte(e.clubeId(), e.fonteId()).forEach(a -> reavaliarAssunto(e.clubeId(), a, agora));
        }
    }

    void reavaliarAssunto(UUID clubeId, String assunto, Instant agora) {
        List<FatoParaVerificar> atuais = fatos.doAssunto(clubeId, assunto);
        if (atuais.isEmpty()) {
            return;
        }
        Map<UUID, Avaliacao> avaliacoes = regra.avaliar(
                assunto, atuais.stream().map(FatoParaVerificar::afirmacao).toList());
        boolean conflitoNovo = false;
        for (FatoParaVerificar f : atuais) {
            Avaliacao a = avaliacoes.get(f.id());
            boolean mudouEstado = f.confianca() != a.confianca()
                    || f.situacao() != a.situacao()
                    || !Objects.equals(f.substituidoPor(), a.substituidoPor());
            boolean mudouResto = f.fontesIndependentes() != a.fontesIndependentes()
                    || f.pesoRegistrado() == null
                    || f.pesoRegistrado().compareTo(f.afirmacao().peso()) != 0;
            if (!mudouEstado && !mudouResto) {
                continue;
            }
            fatos.aplicar(clubeId, f.id(), a, f.afirmacao().peso(), agora);
            if (mudouEstado) {
                fatos.registrarHistorico(
                        clubeId,
                        new HistoricoDoFato(
                                f.id(), agora, EventoDoHistorico.REAVALIADO, a.confianca(), a.situacao(), a.motivo()));
            }
            conflitoNovo |= a.situacao() == SituacaoDoFato.EM_CONFLITO && f.situacao() != SituacaoDoFato.EM_CONFLITO;
        }
        if (conflitoNovo) {
            publicarConflito(clubeId, assunto, atuais, avaliacoes, agora);
        }
    }

    private void publicarConflito(
            UUID clubeId,
            String assunto,
            List<FatoParaVerificar> atuais,
            Map<UUID, Avaliacao> avaliacoes,
            Instant agora) {
        List<FatoParaVerificar> emConflito = atuais.stream()
                .filter(f -> avaliacoes.get(f.id()).situacao() == SituacaoDoFato.EM_CONFLITO)
                .toList();
        List<String> valores = emConflito.stream()
                .map(f -> f.fonte() + ": "
                        + DescricaoDoAssunto.sentido(assunto, f.afirmacao().sentido()))
                .distinct()
                .toList();
        if (valores.size() < 2) {
            return;
        }
        eventos.publicar(new FatosEmConflito(
                UUID.randomUUID(),
                clubeId,
                assunto,
                DescricaoDoAssunto.dado(assunto, emConflito.getLast().valor()),
                valores,
                agora));
    }
}
