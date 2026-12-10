package br.com.gestaofutebol.importacao.aplicacao;

import br.com.gestaofutebol.importacao.dominio.Equivalencia;
import br.com.gestaofutebol.importacao.dominio.Equivalencias;
import br.com.gestaofutebol.importacao.dominio.SituacaoDaEquivalencia;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Equivalência criada pela escolha do gestor (T035, T036): fica {@code LIGADA}, com o gestor em
 * {@code resolvidaPor} e sem passar pela revisão. Uma pendente da mesma chave é resolvida; uma já ligada
 * fica como está. Chamar dentro de transação.
 */
@Component
class LigacoesDoGestor {

    private final Equivalencias equivalencias;
    private final Clock relogio;

    LigacoesDoGestor(Equivalencias equivalencias, Clock relogio) {
        this.equivalencias = equivalencias;
        this.relogio = relogio;
    }

    void ligar(
            UUID clubeId,
            UUID fonteId,
            TipoDeEntidade tipo,
            String idExterno,
            String nome,
            UUID entidade,
            UUID usuarioId) {
        Optional<Equivalencia> gravada = equivalencias.porChave(clubeId, fonteId, tipo, idExterno);
        if (gravada.filter(e -> e.situacao() == SituacaoDaEquivalencia.LIGADA).isPresent()) {
            return;
        }
        Instant agora = Instant.now(relogio);
        equivalencias.salvar(new Equivalencia(
                gravada.map(Equivalencia::id).orElseGet(UUID::randomUUID),
                clubeId,
                fonteId,
                tipo,
                idExterno,
                nome,
                entidade,
                SituacaoDaEquivalencia.LIGADA,
                List.of(),
                false,
                gravada.map(Equivalencia::criadaEm).orElse(agora),
                agora,
                usuarioId));
    }
}
