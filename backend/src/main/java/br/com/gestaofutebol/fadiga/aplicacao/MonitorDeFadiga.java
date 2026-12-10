package br.com.gestaofutebol.fadiga.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.fadiga.dominio.EstadosDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.FadigaAlterada;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A fadiga é calculada na consulta (T017), então nada "muda" no banco quando um atleta passa a
 * fadiga alta. O monitor reavalia o elenco na data de hoje, compara com o último nível conhecido e
 * publica {@link FadigaAlterada} só quando o nível muda. Roda depois de cada lançamento de carga,
 * de minutos e de regras, e periodicamente (a janela anda com o tempo).
 */
@Service
public class MonitorDeFadiga {

    private static final Logger LOG = LoggerFactory.getLogger(MonitorDeFadiga.class);

    public record Mudanca(UUID atletaId, NivelDeFadiga anterior, NivelDeFadiga atual) {}

    private final FadigaServico fadiga;
    private final EstadosDeFadiga estados;
    private final PublicadorDeEventos eventos;
    private final ContextoDeClube contexto;
    private final Calendario calendario;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public MonitorDeFadiga(
            FadigaServico fadiga,
            EstadosDeFadiga estados,
            PublicadorDeEventos eventos,
            ContextoDeClube contexto,
            Calendario calendario,
            PlatformTransactionManager transacoes,
            Clock relogio) {
        this.fadiga = fadiga;
        this.estados = estados;
        this.eventos = eventos;
        this.contexto = contexto;
        this.calendario = calendario;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.relogio = relogio;
    }

    /** @return as mudanças de nível publicadas agora */
    public List<Mudanca> reavaliar(UUID clubeId) {
        List<Mudanca> mudancas = contexto.executarComo(clubeId, () -> transacao.execute(s -> comparar(clubeId)));
        return mudancas == null ? List.of() : mudancas;
    }

    public void reavaliarTodos() {
        for (UUID clubeId : estados.clubesComAtletas()) {
            try {
                reavaliar(clubeId);
            } catch (RuntimeException e) {
                LOG.error("Reavaliação da fadiga do clube {} falhou", clubeId, e);
            }
        }
    }

    private List<Mudanca> comparar(UUID clubeId) {
        estados.travar(clubeId);
        Instant agora = Instant.now(relogio);
        FadigaServico.Avaliacoes avaliacoes = fadiga.avaliarDoClube(clubeId, calendario.hoje());
        Map<UUID, NivelDeFadiga> conhecidos = estados.doClube(clubeId);
        List<Mudanca> mudancas = new ArrayList<>();
        for (FadigaServico.FadigaDoAtleta a : avaliacoes.atletas()) {
            NivelDeFadiga atual = a.avaliacao().nivel();
            NivelDeFadiga conhecido = conhecidos.get(a.atletaId());
            if (conhecido == atual) {
                continue;
            }
            estados.salvar(clubeId, a.atletaId(), atual, agora);
            // Atleta visto pela primeira vez: o ponto de partida é "não calculado".
            NivelDeFadiga anterior = conhecido == null ? NivelDeFadiga.NAO_CALCULADO : conhecido;
            if (anterior == atual) {
                continue;
            }
            eventos.publicar(new FadigaAlterada(
                    clubeId,
                    a.atletaId(),
                    UUID.randomUUID(),
                    anterior,
                    atual,
                    a.avaliacao().motivos(),
                    avaliacoes.referencia()));
            mudancas.add(new Mudanca(a.atletaId(), anterior, atual));
        }
        return mudancas;
    }
}
