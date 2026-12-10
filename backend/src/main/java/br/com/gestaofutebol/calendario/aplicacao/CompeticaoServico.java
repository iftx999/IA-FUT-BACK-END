package br.com.gestaofutebol.calendario.aplicacao;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.RegulamentoDisciplinar;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Competições do clube do contexto. */
@Service
public class CompeticaoServico {

    private final Competicoes competicoes;
    private final ContextoDeClube contexto;

    public CompeticaoServico(Competicoes competicoes, ContextoDeClube contexto) {
        this.competicoes = competicoes;
        this.contexto = contexto;
    }

    /** Da temporada mais recente para a mais antiga. Um clube tem poucas competições por temporada. */
    @Transactional(readOnly = true)
    public Pagina<Competicao> listar(PedidoPagina pedido) {
        List<Competicao> todas = competicoes.doClube(contexto.clubeAtual());
        return Pagina.de(todas, pedido);
    }

    @Transactional(readOnly = true)
    public Competicao porId(UUID id) {
        return carregar(id);
    }

    @Transactional
    public Competicao cadastrar(String nome, Serie serie, int temporada, TipoCompeticao tipo) {
        return cadastrar(nome, serie, temporada, tipo, RegulamentoDisciplinar.PADRAO);
    }

    @Transactional
    public Competicao cadastrar(
            String nome, Serie serie, int temporada, TipoCompeticao tipo, RegulamentoDisciplinar regulamento) {
        return salvarSemRepetir(Competicao.nova(contexto.clubeAtual(), nome, serie, temporada, tipo, regulamento));
    }

    /** Mudar o regulamento recalcula pendurados e suspensos da competição (o cálculo é sempre derivado). */
    @Transactional
    public Competicao atualizar(
            UUID id, String nome, Serie serie, int temporada, TipoCompeticao tipo, RegulamentoDisciplinar regulamento) {
        return salvarSemRepetir(carregar(id).comDados(nome, serie, temporada, tipo, regulamento));
    }

    private Competicao salvarSemRepetir(Competicao competicao) {
        if (competicoes.existeOutraComNome(
                competicao.clubeId(), competicao.nomeBusca(), competicao.temporada(), competicao.id())) {
            throw new ConflitoException(
                    "Já existe a competição \"" + competicao.nome() + "\" em " + competicao.temporada() + ".");
        }
        return competicoes.salvar(competicao);
    }

    private Competicao carregar(UUID id) {
        return competicoes
                .porId(contexto.clubeAtual(), id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Competição não encontrada."));
    }
}
