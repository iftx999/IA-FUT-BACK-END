package br.com.gestaofutebol.elenco.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.elenco.dominio.FiltroDeAtletas;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.elenco.dominio.StatusAtleta;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ElencoServicoTest {

    private static final UUID CLUBE = UUID.randomUUID();

    private final AtletasEmMemoria atletas = new AtletasEmMemoria();
    private final ElencoServico servico = new ElencoServico(
            atletas,
            new StatusDoAtletaServico((clubeId, ids) -> java.util.Map.of(), (clubeId, ids) -> java.util.Map.of()),
            new ContextoFixo(),
            new Calendario(Clock.fixed(Instant.parse("2026-03-10T12:00:00Z"), ZoneOffset.UTC)));

    @BeforeEach
    void elencoDeCincoAtletas() {
        for (String nome : List.of("Eva", "Ana", "Dani", "Bia", "Caio")) {
            servico.cadastrar(nome, Posicao.ZAGUEIRO, LocalDate.of(2000, 1, 1));
        }
    }

    private static FiltroDeAtletas filtro(Optional<StatusAtleta> status) {
        return new FiltroDeAtletas(Optional.empty(), Optional.empty(), status, true);
    }

    @Test
    void paginaEmOrdemAlfabeticaComTotal() {
        Pagina<AtletaComStatus> p1 = servico.listar(filtro(Optional.empty()), new PedidoPagina(0, 2));
        Pagina<AtletaComStatus> p3 = servico.listar(filtro(Optional.empty()), new PedidoPagina(2, 2));
        Pagina<AtletaComStatus> alem = servico.listar(filtro(Optional.empty()), new PedidoPagina(9, 2));

        assertThat(p1.itens()).extracting(a -> a.atleta().nome()).containsExactly("Ana", "Bia");
        assertThat(p1.total()).isEqualTo(5);
        assertThat(p1.totalPaginas()).isEqualTo(3);
        assertThat(p3.itens()).extracting(a -> a.atleta().nome()).containsExactly("Eva");
        assertThat(alem.itens()).isEmpty();
        assertThat(alem.total()).isEqualTo(5);
    }

    @Test
    void filtroDeStatusEhAplicadoAntesDaPaginacao() {
        assertThat(servico.listar(filtro(Optional.of(StatusAtleta.APTO)), new PedidoPagina(0, 10))
                        .total())
                .isEqualTo(5);
        Pagina<AtletaComStatus> lesionados =
                servico.listar(filtro(Optional.of(StatusAtleta.LESIONADO)), new PedidoPagina(0, 10));
        assertThat(lesionados.total()).isZero();
        assertThat(lesionados.itens()).isEmpty();
    }

    @Test
    void atletaDeOutroClubeNaoEhEncontrado() {
        Atleta deFora = atletas.salvar(Atleta.novo(
                UUID.randomUUID(), "Zé", Posicao.GOLEIRO, LocalDate.of(2000, 1, 1), LocalDate.of(2026, 1, 1)));
        assertThatThrownBy(() -> servico.porId(deFora.id())).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> servico.inativar(deFora.id())).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    private static final class ContextoFixo implements ContextoDeClube {
        @Override
        public Optional<UUID> clubeAtualOpcional() {
            return Optional.of(CLUBE);
        }

        @Override
        public <T> T executarComo(UUID clubeId, Supplier<T> acao) {
            return acao.get();
        }
    }

    private static final class AtletasEmMemoria implements Atletas {
        private final List<Atleta> todos = new ArrayList<>();

        @Override
        public Optional<Atleta> porId(UUID clubeId, UUID id) {
            return todos.stream()
                    .filter(a -> a.id().equals(id) && a.clubeId().equals(clubeId))
                    .findFirst();
        }

        @Override
        public List<Atleta> buscar(UUID clubeId, FiltroDeAtletas filtro) {
            return todos.stream()
                    .filter(a -> a.clubeId().equals(clubeId) && a.ativo() == filtro.ativo())
                    .sorted(Comparator.comparing(Atleta::nomeParaBusca))
                    .toList();
        }

        @Override
        public List<Atleta> porIds(UUID clubeId, java.util.Collection<UUID> ids) {
            return todos.stream()
                    .filter(a -> a.clubeId().equals(clubeId) && ids.contains(a.id()))
                    .toList();
        }

        @Override
        public Atleta salvar(Atleta atleta) {
            todos.removeIf(a -> a.id().equals(atleta.id()));
            todos.add(atleta);
            return atleta;
        }
    }
}
