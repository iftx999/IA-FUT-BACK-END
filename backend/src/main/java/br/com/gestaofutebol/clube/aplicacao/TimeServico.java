package br.com.gestaofutebol.clube.aplicacao;

import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Times globais: busca e cadastro de adversários. */
@Service
public class TimeServico {

    private final Times times;

    public TimeServico(Times times) {
        this.times = times;
    }

    @Transactional(readOnly = true)
    public Pagina<Time> buscar(String trecho, PedidoPagina pedido) {
        return times.buscar(TextoDeBusca.normalizar(trecho), pedido);
    }

    /** Cadastra um time novo. Nome repetido (ignorando acento e maiúsculas) é conflito. */
    @Transactional
    public Time cadastrar(String nome, String sigla) {
        Time novo = Time.novo(nome, sigla);
        if (times.existeComNome(novo.nomeBusca())) {
            throw new ConflitoException("Já existe um time com o nome \"" + novo.nome() + "\".");
        }
        return times.salvar(novo);
    }
}
