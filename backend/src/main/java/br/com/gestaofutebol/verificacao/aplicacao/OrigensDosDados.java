package br.com.gestaofutebol.verificacao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Selo de origem dos dados externos mostrados nas telas (T014): qual fonte, quando e com que
 * confiança. Aberto a todos os perfis, porque quem vê a partida ou o cartão precisa saber de onde ele
 * veio. Não expõe URL nem coleta: isso fica com o analista.
 */
@Service
public class OrigensDosDados {

    public static final int MAXIMO_DE_ITENS = 100;

    private final FatosVerificados fatos;
    private final ContextoDeClube contexto;

    public OrigensDosDados(FatosVerificados fatos, ContextoDeClube contexto) {
        this.fatos = fatos;
        this.contexto = contexto;
    }

    @Transactional(readOnly = true)
    public List<FatoVerificado> de(Collection<UUID> itens) {
        if (itens.size() > MAXIMO_DE_ITENS) {
            throw new IllegalArgumentException("no máximo " + MAXIMO_DE_ITENS + " itens por consulta");
        }
        return fatos.porEntidades(contexto.clubeAtual(), itens);
    }
}
