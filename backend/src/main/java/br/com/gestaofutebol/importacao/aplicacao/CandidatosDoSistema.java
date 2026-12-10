package br.com.gestaofutebol.importacao.aplicacao;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.elenco.dominio.FiltroDeAtletas;
import br.com.gestaofutebol.importacao.dominio.Reconciliador.Candidato;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Com o que um nome da fonte pode ser ligado: times (globais), atletas ativos do clube e competições do
 * clube (da mesma temporada, quando informada).
 */
@Component
class CandidatosDoSistema {

    private final Times times;
    private final Atletas atletas;
    private final Competicoes competicoes;

    CandidatosDoSistema(Times times, Atletas atletas, Competicoes competicoes) {
        this.times = times;
        this.atletas = atletas;
        this.competicoes = competicoes;
    }

    List<Candidato> de(TipoDeEntidade tipo, UUID clubeId, OptionalInt temporada) {
        return switch (tipo) {
            case TIME -> todosOsTimes();
            case ATLETA ->
                atletas
                        .buscar(
                                clubeId,
                                new FiltroDeAtletas(Optional.empty(), Optional.empty(), Optional.empty(), true))
                        .stream()
                        .map(a -> new Candidato(a.id(), a.nome()))
                        .toList();
            case COMPETICAO ->
                competicoes.doClube(clubeId).stream()
                        .filter(c -> temporada.isEmpty() || c.temporada() == temporada.getAsInt())
                        .map(c -> new Candidato(c.id(), rotulo(c)))
                        .toList();
            case PARTIDA, CARTAO -> List.of();
        };
    }

    /** Nome da entidade, se ela existe e é do clube (validação da escolha do analista). */
    Optional<String> nome(TipoDeEntidade tipo, UUID clubeId, UUID id) {
        return switch (tipo) {
            case TIME -> times.porId(id).map(Time::nome);
            case ATLETA -> atletas.porId(clubeId, id).filter(Atleta::ativo).map(Atleta::nome);
            case COMPETICAO -> competicoes.porId(clubeId, id).map(CandidatosDoSistema::rotulo);
            case PARTIDA, CARTAO -> Optional.empty();
        };
    }

    private List<Candidato> todosOsTimes() {
        List<Candidato> todos = new ArrayList<>();
        for (int pagina = 0; ; pagina++) {
            Pagina<Time> p = times.buscar("", new PedidoPagina(pagina, PedidoPagina.TAMANHO_MAXIMO));
            p.itens().forEach(t -> todos.add(new Candidato(t.id(), t.nome())));
            if (pagina + 1 >= p.totalPaginas()) {
                return todos;
            }
        }
    }

    private static String rotulo(Competicao c) {
        return c.nome() + " " + c.temporada();
    }
}
