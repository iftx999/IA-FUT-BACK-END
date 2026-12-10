package br.com.gestaofutebol.clube.aplicacao;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cria um clube novo, com um time existente ou um time novo. Uso interno: seed de desenvolvimento, testes e, no futuro, a
 * comando de cadastro de clube (T038). Não há autoatendimento.
 */
@Service
public class ProvisionamentoDeClube {

    private final Clubes clubes;
    private final Times times;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;

    public ProvisionamentoDeClube(Clubes clubes, Times times, ContextoDeClube contexto, TransactionTemplate transacao) {
        this.clubes = clubes;
        this.times = times;
        this.contexto = contexto;
        this.transacao = transacao;
    }

    /**
     * Cria o clube a partir de um time já cadastrado (os da Série A e B vêm na carga inicial). O
     * clube é gravado já no próprio contexto, para passar pela política de RLS.
     */
    public Clube provisionar(UUID timeId, String nomeClube, Serie serie) {
        UUID clubeId = UUID.randomUUID();
        return contexto.executarComo(
                clubeId,
                () -> transacao.execute(status -> {
                    Time time =
                            times.porId(timeId).orElseThrow(() -> new IllegalArgumentException("time não encontrado"));
                    return clubes.salvar(new Clube(clubeId, time.id(), nomeClube, serie));
                }));
    }

    /**
     * Grava o clube na transação de quem chama, que já precisa estar no contexto de {@code clubeId}. Serve para
     * criar o clube e o primeiro gestor juntos (T038).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Clube gravar(UUID clubeId, Time time, String nomeClube, Serie serie) {
        return clubes.salvar(new Clube(clubeId, time.id(), nomeClube, serie));
    }

    /** Cria o clube e um time novo para ele. */
    public Clube provisionar(String nomeTime, String siglaTime, String nomeClube, Serie serie) {
        UUID clubeId = UUID.randomUUID();
        return contexto.executarComo(
                clubeId,
                () -> transacao.execute(status -> {
                    Time time = times.salvar(Time.novo(nomeTime, siglaTime));
                    return clubes.salvar(new Clube(clubeId, time.id(), nomeClube, serie));
                }));
    }
}
