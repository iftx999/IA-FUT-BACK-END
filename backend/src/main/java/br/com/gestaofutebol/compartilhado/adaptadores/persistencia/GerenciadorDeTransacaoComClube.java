package br.com.gestaofutebol.compartilhado.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import jakarta.persistence.EntityManagerFactory;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Ao abrir cada transação, grava o clube do contexto na variável {@code app.clube_id} da conexão,
 * com escopo de transação (equivale a {@code SET LOCAL}). As políticas de RLS leem essa variável.
 * Ao fim da transação o valor some, então uma conexão devolvida ao pool nunca carrega o clube anterior.
 */
public class GerenciadorDeTransacaoComClube extends JpaTransactionManager {

    private static final String DEFINIR_CLUBE = "select set_config('app.clube_id', ?, true)";

    private final transient ContextoDeClube contexto;

    public GerenciadorDeTransacaoComClube(EntityManagerFactory fabrica, ContextoDeClube contexto) {
        super(fabrica);
        this.contexto = contexto;
    }

    @Override
    protected void doBegin(Object transacao, TransactionDefinition definicao) {
        super.doBegin(transacao, definicao);
        Optional<UUID> clube = contexto.clubeAtualOpcional();
        if (clube.isEmpty()) {
            return;
        }
        ConnectionHolder conexao = (ConnectionHolder) TransactionSynchronizationManager.getResource(obterDataSource());
        try (PreparedStatement ps = conexao.getConnection().prepareStatement(DEFINIR_CLUBE)) {
            ps.setString(1, clube.get().toString());
            ps.execute();
        } catch (SQLException | RuntimeException e) {
            doCleanupAfterCompletion(transacao);
            throw new CannotCreateTransactionException("Falha ao aplicar o contexto do clube", e);
        }
    }

    private javax.sql.DataSource obterDataSource() {
        javax.sql.DataSource ds = getDataSource();
        if (ds == null) {
            throw new IllegalStateException("JpaTransactionManager sem DataSource");
        }
        return ds;
    }
}
