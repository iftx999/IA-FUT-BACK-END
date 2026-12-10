package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Optional;
import java.util.UUID;

/** Relatórios publicados. Nunca se apaga nem altera: gerar de novo cria a versão seguinte da partida. */
public interface RelatoriosDoAdversario {

    /** Grava com a próxima versão da partida (a primeira é 1), com os fatos citados. */
    RelatorioGerado gravar(UUID clubeId, RelatorioDoAdversario relatorio, UUID geradoPor);

    Optional<RelatorioGerado> porId(UUID clubeId, UUID id);

    /** A versão publicada logo antes de {@code versao} na partida, se houver. */
    Optional<RelatorioGerado> anterior(UUID clubeId, UUID partidaId, int versao);

    /** Da versão mais nova para a mais antiga. */
    Pagina<RelatorioGerado> daPartida(UUID clubeId, UUID partidaId, PedidoPagina pedido);
}
