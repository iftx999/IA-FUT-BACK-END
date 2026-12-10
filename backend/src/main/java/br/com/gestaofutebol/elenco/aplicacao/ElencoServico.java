package br.com.gestaofutebol.elenco.aplicacao;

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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso do elenco, sempre no clube do contexto. */
@Service
public class ElencoServico {

    private final Atletas atletas;
    private final StatusDoAtletaServico status;
    private final ContextoDeClube contexto;
    private final Calendario calendario;

    public ElencoServico(
            Atletas atletas, StatusDoAtletaServico status, ContextoDeClube contexto, Calendario calendario) {
        this.atletas = atletas;
        this.status = status;
        this.contexto = contexto;
        this.calendario = calendario;
    }

    /**
     * Lista paginada. Como o status é derivado, os filtros de banco vêm primeiro, o de status é
     * aplicado em memória e a página é recortada no fim. O elenco de um clube tem dezenas de atletas,
     * então a carga é pequena; rever se a lista passar a incluir categorias de base inteiras.
     */
    @Transactional(readOnly = true)
    public Pagina<AtletaComStatus> listar(FiltroDeAtletas filtro, PedidoPagina pedido) {
        List<Atleta> candidatos = atletas.buscar(contexto.clubeAtual(), filtro);
        Map<UUID, StatusAtleta> statusPorAtleta = status.statusDe(candidatos);
        List<AtletaComStatus> filtrados = candidatos.stream()
                .map(a -> new AtletaComStatus(a, statusPorAtleta.get(a.id())))
                .filter(a -> filtro.status().map(s -> s == a.status()).orElse(true))
                .toList();
        int inicio = Math.min(pedido.pagina() * pedido.tamanho(), filtrados.size());
        int fim = Math.min(inicio + pedido.tamanho(), filtrados.size());
        return new Pagina<>(filtrados.subList(inicio, fim), pedido.pagina(), pedido.tamanho(), filtrados.size());
    }

    @Transactional(readOnly = true)
    public AtletaComStatus porId(UUID id) {
        return comStatus(carregar(id));
    }

    @Transactional
    public AtletaComStatus cadastrar(String nome, Posicao posicao, LocalDate dataNascimento) {
        Atleta novo = Atleta.novo(contexto.clubeAtual(), nome, posicao, dataNascimento, calendario.hoje());
        return comStatus(atletas.salvar(novo));
    }

    @Transactional
    public AtletaComStatus atualizar(UUID id, String nome, Posicao posicao, LocalDate dataNascimento) {
        return alterar(id, a -> a.comDados(nome, posicao, dataNascimento, calendario.hoje()));
    }

    @Transactional
    public AtletaComStatus inativar(UUID id) {
        return alterar(id, Atleta::inativado);
    }

    @Transactional
    public AtletaComStatus reativar(UUID id) {
        return alterar(id, Atleta::reativado);
    }

    Atleta carregar(UUID id) {
        return atletas.porId(contexto.clubeAtual(), id).orElseThrow(() -> new RecursoNaoEncontradoException("Atleta"));
    }

    private AtletaComStatus alterar(UUID id, UnaryOperator<Atleta> mudanca) {
        return comStatus(atletas.salvar(mudanca.apply(carregar(id))));
    }

    private AtletaComStatus comStatus(Atleta atleta) {
        return new AtletaComStatus(atleta, status.statusDe(atleta));
    }
}
