package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.ingestao.dominio.AcoesNaColeta;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.JanelaDeColeta;
import br.com.gestaofutebol.ingestao.dominio.TipoDeAcao;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grava no histórico do painel (T019) quem fez o quê sobre a coleta: reexecução, pausa, ativação,
 * nomes ligados ou ignorados e conflitos resolvidos. Usado pelo painel e pela revisão de nomes.
 */
@Component
public class RegistroDeAcoes {

    private final AcoesNaColeta acoes;
    private final FontesDeDados fontes;
    private final ContextoDeClube contexto;
    private final Clock relogio;

    public RegistroDeAcoes(AcoesNaColeta acoes, FontesDeDados fontes, ContextoDeClube contexto, Clock relogio) {
        this.acoes = acoes;
        this.fontes = fontes;
        this.contexto = contexto;
        this.relogio = relogio;
    }

    @Transactional
    public void registrar(UUID usuarioId, TipoDeAcao tipo, UUID alvoId, String descricao) {
        acoes.registrar(contexto.clubeAtual(), usuarioId, tipo, alvoId, descricao, Instant.now(relogio));
    }

    @Transactional
    public void registrarReexecucao(UUID usuarioId, ColetaBruta nova) {
        String fonte = fontes.porId(contexto.clubeAtual(), nova.fonteId())
                .map(FonteDados::nome)
                .orElse("Fonte");
        registrar(
                usuarioId,
                TipoDeAcao.REEXECUTAR_COLETA,
                nova.id(),
                "Reexecutou a coleta de " + fonte + " (" + JanelaDeColeta.descrever(nova.antecedencia()) + ")");
    }
}
